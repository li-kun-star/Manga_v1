package com.lizi.manga_v1.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.IdUtil;
import com.lizi.manga_v1.Exception.BusinessException;
import com.lizi.manga_v1.common.ErrorCode;
import com.lizi.manga_v1.common.PageResult;
import com.lizi.manga_v1.entity.Activity;
import com.lizi.manga_v1.entity.ActivitySubmission;
import com.lizi.manga_v1.entity.ActivityVote;
import com.lizi.manga_v1.mapper.ActivityMapper;
import com.lizi.manga_v1.mapper.ActivitySubmissionMapper;
import com.lizi.manga_v1.mapper.ActivityVoteMapper;
import com.lizi.manga_v1.model.dto.ActivitySaveDTO;
import com.lizi.manga_v1.model.dto.ActivitySubmissionQueryDTO;
import com.lizi.manga_v1.model.vo.ActivitySubmissionVO;
import com.lizi.manga_v1.model.vo.ActivityVO;
import com.lizi.manga_v1.model.vo.FreehandVO;
import com.lizi.manga_v1.model.vo.UserVO;
import com.lizi.manga_v1.model.vo.VoteResultVO;
import com.lizi.manga_v1.service.ActivityService;
import com.lizi.manga_v1.service.FreehandService;
import com.lizi.manga_v1.util.ImageValidator;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.List;

import static com.lizi.manga_v1.constant.RedisConstants.USER_LOGIN_STATE;

@Service
@Slf4j
public class ActivityServiceImpl implements ActivityService {

    /** 活动封面复用手绘图 bucket，通过 activity/cover 前缀区分 */
    private static final String BUCKET = "freehand";

    private static final String COVER_PREFIX = "activity/cover/";

    @Resource
    private ActivityMapper activityMapper;

    @Resource
    private ActivitySubmissionMapper submissionMapper;

    @Resource
    private ActivityVoteMapper voteMapper;

    @Resource
    private FreehandService freehandService;

    @Resource
    private S3Client s3Client;

    @Value("${rufs.url}")
    private String url;

    @Override
    public ActivityVO current(HttpServletRequest request) {
        Activity activity = activityMapper.getActive(LocalDateTime.now());
        if (activity == null) {
            activity = activityMapper.getLatestPublished();
        }
        return activity == null ? null : toVO(activity, getOptionalUserId(request));
    }

    @Override
    public ActivityVO detail(Long id, HttpServletRequest request) {
        return toVO(requirePublished(id), getOptionalUserId(request));
    }

    @Override
    public List<ActivityVO> history() {
        return activityMapper.listEnded(LocalDateTime.now()).stream()
                .map(activity -> toVO(activity, null))
                .toList();
    }

    @Override
    public PageResult<ActivitySubmissionVO> submissions(Long activityId, ActivitySubmissionQueryDTO queryDTO,
                                                        HttpServletRequest request) {
        requirePublished(activityId);
        Long userId = getOptionalUserId(request);
        long offset = ((long) queryDTO.getPageNum() - 1) * queryDTO.getPageSize();
        String sort = "latest".equals(queryDTO.getSort()) ? "latest" : "votes";
        Long keywordSubmissionId = parseKeywordSubmissionId(queryDTO.getKeyword());

        List<ActivitySubmission> submissions = submissionMapper.listByActivity(
                activityId, offset, queryDTO.getPageSize(), sort, keywordSubmissionId);
        Long total = submissionMapper.countByActivity(activityId, keywordSubmissionId);
        Long myVoteSubmissionId = myVoteSubmissionId(activityId, userId);

        List<ActivitySubmissionVO> list = submissions.stream()
                .map(submission -> toSubmissionVO(submission, myVoteSubmissionId, userId))
                .toList();
        return new PageResult<>(list, total, queryDTO.getPageNum(), queryDTO.getPageSize());
    }

    @Override
    public ActivitySubmissionVO submit(Long activityId, MultipartFile file, HttpServletRequest request) {
        Activity activity = requirePublished(activityId);
        requireActive(activity);

        Long userId = getCurrentUserId(request);
        if (submissionMapper.getByActivityAndUser(activityId, userId) != null) {
            throw new BusinessException(ErrorCode.CONFLICT, "每个活动只能投稿一张作品");
        }

        String category = activity.getCategory() == null || activity.getCategory().isBlank()
                ? "手绘"
                : activity.getCategory();
        FreehandVO freehand = freehandService.add(file, category, request);

        ActivitySubmission submission = new ActivitySubmission();
        submission.setActivityId(activityId);
        submission.setFreehandId(freehand.getId());
        submission.setUserId(userId);
        try {
            submissionMapper.add(submission);
        } catch (RuntimeException e) {
            // 投稿失败时回收刚上传的手绘图，避免产生未参赛的孤儿作品
            deleteFreehandQuietly(freehand.getId(), request);
            if (e instanceof DuplicateKeyException) {
                throw new BusinessException(ErrorCode.CONFLICT, "每个活动只能投稿一张作品");
            }
            throw e;
        }
        return toSubmissionVO(submissionMapper.getById(submission.getId()), null, userId);
    }

    @Override
    @Transactional
    public VoteResultVO vote(Long activityId, Long submissionId, HttpServletRequest request) {
        Activity activity = requirePublished(activityId);
        requireActive(activity);

        Long userId = getCurrentUserId(request);
        ActivitySubmission target = submissionMapper.getById(submissionId);
        if (target == null || !activityId.equals(target.getActivityId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "参赛作品不存在");
        }
        if (userId.equals(target.getUserId())) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "不能给自己的作品投票");
        }

        ActivityVote existing = voteMapper.getByActivityAndUser(activityId, userId);
        if (existing != null && submissionId.equals(existing.getSubmissionId())) {
            // 再点一次 = 取消投票
            voteMapper.deleteById(existing.getId());
            submissionMapper.decreaseVoteCount(submissionId);
            return buildVoteResult(null, submissionId, submissionId, activityId);
        }

        Long previousSubmissionId = existing == null ? null : existing.getSubmissionId();
        if (existing != null) {
            // 一人一票：改投先把旧票作废
            voteMapper.deleteById(existing.getId());
            submissionMapper.decreaseVoteCount(previousSubmissionId);
        }

        ActivityVote vote = new ActivityVote();
        vote.setActivityId(activityId);
        vote.setSubmissionId(submissionId);
        vote.setUserId(userId);
        try {
            voteMapper.insert(vote);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.CONFLICT, "操作过快，请重试");
        }
        submissionMapper.increaseVoteCount(submissionId);
        return buildVoteResult(submissionId, previousSubmissionId, submissionId, activityId);
    }

    @Override
    public List<ActivityVO> adminList() {
        return activityMapper.listAll().stream()
                .map(activity -> toVO(activity, null))
                .toList();
    }

    @Override
    public ActivityVO create(ActivitySaveDTO saveDTO) {
        validateTimeRange(saveDTO);
        Activity activity = toEntity(saveDTO);
        activityMapper.add(activity);
        return toVO(activityMapper.getById(activity.getId()), null);
    }

    @Override
    public ActivityVO update(Long id, ActivitySaveDTO saveDTO) {
        validateTimeRange(saveDTO);
        Activity activity = toEntity(saveDTO);
        activity.setId(id);
        if (activityMapper.update(activity) == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "活动不存在");
        }
        return toVO(activityMapper.getById(id), null);
    }

    @Override
    public String uploadCover(MultipartFile file) {
        ImageValidator.ImageFile imageFile = ImageValidator.validate(file);
        String objectKey = COVER_PREFIX + IdUtil.randomUUID() + "." + imageFile.extension();
        try (InputStream in = file.getInputStream()) {
            s3Client.putObject(
                    PutObjectRequest.builder()
                            .bucket(BUCKET)
                            .key(objectKey)
                            .contentType(imageFile.contentType())
                            .build(),
                    RequestBody.fromInputStream(in, file.getSize())
            );
        } catch (IOException | SdkException e) {
            log.error("活动封面上传失败，key={}", objectKey, e);
            throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(), "活动封面上传失败");
        }
        return url + "/" + BUCKET + "/" + objectKey;
    }

    private Activity requirePublished(Long id) {
        Activity activity = activityMapper.getById(id);
        if (activity == null || activity.getPublished() == null || activity.getPublished() != 1) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "活动不存在");
        }
        return activity;
    }

    /**
     * 边投边比：开始后即可投稿和投票，截止时间一到立即定格
     */
    private void requireActive(Activity activity) {
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(activity.getStartTime())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "活动还未开始");
        }
        if (now.isAfter(activity.getEndTime())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "活动已结束，榜单已定格");
        }
    }

    private void validateTimeRange(ActivitySaveDTO saveDTO) {
        if (!saveDTO.getEndTime().isAfter(saveDTO.getStartTime())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "截止时间必须晚于开始时间");
        }
    }

    /**
     * 作品编号精确搜索：支持 12、NO.0012、#12 等写法，非数字直接拒绝
     */
    private Long parseKeywordSubmissionId(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        String digits = keyword.trim()
                .replaceAll("(?i)^no[.\\s#]*", "")
                .replaceAll("[^0-9]", "");
        if (digits.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "作品编号需为数字");
        }
        try {
            return Long.parseLong(digits);
        } catch (NumberFormatException e) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "作品编号需为数字");
        }
    }

    private Activity toEntity(ActivitySaveDTO saveDTO) {
        Activity activity = new Activity();
        activity.setTitle(saveDTO.getTitle().trim());
        activity.setTheme(saveDTO.getTheme() == null ? "" : saveDTO.getTheme().trim());
        activity.setCategory(saveDTO.getCategory().trim());
        activity.setCoverUrl(saveDTO.getCoverUrl() == null ? "" : saveDTO.getCoverUrl().trim());
        activity.setRuleText(saveDTO.getRuleText());
        activity.setStartTime(saveDTO.getStartTime());
        activity.setEndTime(saveDTO.getEndTime());
        activity.setPublished(Boolean.TRUE.equals(saveDTO.getPublished()) ? 1 : 0);
        return activity;
    }

    private VoteResultVO buildVoteResult(Long submissionId, Long previousSubmissionId,
                                         Long countSubmissionId, Long activityId) {
        ActivitySubmission current = submissionMapper.getById(countSubmissionId);
        VoteResultVO result = new VoteResultVO();
        result.setSubmissionId(submissionId);
        result.setPreviousSubmissionId(previousSubmissionId);
        result.setVoteCount(current == null ? 0 : current.getVoteCount());
        result.setTotalVotes(voteMapper.countByActivity(activityId));
        return result;
    }

    private ActivityVO toVO(Activity activity, Long userId) {
        ActivityVO vo = BeanUtil.copyProperties(activity, ActivityVO.class);
        vo.setStatus(statusOf(activity));
        vo.setSubmissionCount(submissionMapper.countByActivity(activity.getId(), null));
        vo.setVoteCount(voteMapper.countByActivity(activity.getId()));
        if (userId != null) {
            ActivitySubmission mine = submissionMapper.getByActivityAndUser(activity.getId(), userId);
            vo.setMySubmissionId(mine == null ? null : mine.getId());
            vo.setMyVoteSubmissionId(myVoteSubmissionId(activity.getId(), userId));
        }
        return vo;
    }

    private ActivitySubmissionVO toSubmissionVO(ActivitySubmission submission, Long myVoteSubmissionId, Long userId) {
        ActivitySubmissionVO vo = BeanUtil.copyProperties(submission, ActivitySubmissionVO.class);
        vo.setSubmittedAt(submission.getCreateTime());
        vo.setVotedByMe(myVoteSubmissionId != null && myVoteSubmissionId.equals(submission.getId()));
        vo.setMine(userId != null && userId.equals(submission.getUserId()));
        return vo;
    }

    private Long myVoteSubmissionId(Long activityId, Long userId) {
        if (userId == null) {
            return null;
        }
        ActivityVote vote = voteMapper.getByActivityAndUser(activityId, userId);
        return vote == null ? null : vote.getSubmissionId();
    }

    private String statusOf(Activity activity) {
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(activity.getStartTime())) {
            return "upcoming";
        }
        if (now.isAfter(activity.getEndTime())) {
            return "ended";
        }
        return "active";
    }

    private void deleteFreehandQuietly(Long freehandId, HttpServletRequest request) {
        try {
            freehandService.delete(freehandId, request);
        } catch (RuntimeException e) {
            log.warn("投稿失败后回收手绘图失败，freehandId={}", freehandId, e);
        }
    }

    /**
     * 从 Session 中取当前登录用户 ID，游客返回 null
     */
    private Long getOptionalUserId(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object userObject = session == null ? null : session.getAttribute(USER_LOGIN_STATE);
        return userObject instanceof UserVO user ? user.getId() : null;
    }

    /**
     * 从 Session 中取当前登录用户 ID
     */
    private Long getCurrentUserId(HttpServletRequest request) {
        Object userObject = request.getSession().getAttribute(USER_LOGIN_STATE);
        if (!(userObject instanceof UserVO user)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED.getCode(), "用户未登录");
        }
        return user.getId();
    }
}
