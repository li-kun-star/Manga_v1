package com.lizi.manga_v1.controller;

import com.lizi.manga_v1.annotation.RequireLogin;
import com.lizi.manga_v1.common.PageResult;
import com.lizi.manga_v1.common.Result;
import com.lizi.manga_v1.model.dto.ActivitySubmissionQueryDTO;
import com.lizi.manga_v1.model.dto.ActivityVoteDTO;
import com.lizi.manga_v1.model.vo.ActivitySubmissionVO;
import com.lizi.manga_v1.model.vo.ActivityVO;
import com.lizi.manga_v1.model.vo.VoteResultVO;
import com.lizi.manga_v1.service.ActivityService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 手绘活动对外接口：浏览、投稿、投票。
 */
@RestController
@RequestMapping("/activity")
public class ActivityController {

    @Resource
    private ActivityService activityService;

    /**
     * 当前活动，游客可访问；没有活动时返回 null
     */
    @GetMapping("/current")
    public Result<ActivityVO> current(HttpServletRequest request) {
        return Result.success(activityService.current(request));
    }

    /**
     * 往期活动列表
     */
    @GetMapping("/list")
    public Result<List<ActivityVO>> history() {
        return Result.success(activityService.history());
    }

    /**
     * 活动详情，游客可访问
     */
    @GetMapping("/{id}")
    public Result<ActivityVO> detail(@PathVariable Long id, HttpServletRequest request) {
        return Result.success(activityService.detail(id, request));
    }

    /**
     * 活动参赛作品列表，默认按票数排序，同票按投稿时间升序
     */
    @GetMapping("/{id}/submissions")
    public Result<PageResult<ActivitySubmissionVO>> submissions(@PathVariable Long id,
                                                                @Valid ActivitySubmissionQueryDTO queryDTO,
                                                                HttpServletRequest request) {
        return Result.success(activityService.submissions(id, queryDTO, request));
    }

    /**
     * 活动投稿：上传手绘图并绑定当前活动，每个活动每人限一张
     */
    @RequireLogin
    @PostMapping("/{id}/submit")
    public Result<ActivitySubmissionVO> submit(@PathVariable Long id,
                                               @RequestParam("file") MultipartFile file,
                                               HttpServletRequest request) {
        return Result.success(activityService.submit(id, file, request));
    }

    /**
     * 投票 / 取消投票 / 改投，全活动每人一票
     */
    @RequireLogin
    @PostMapping("/{id}/vote")
    public Result<VoteResultVO> vote(@PathVariable Long id,
                                     @Valid @RequestBody ActivityVoteDTO voteDTO,
                                     HttpServletRequest request) {
        return Result.success(activityService.vote(id, voteDTO.getSubmissionId(), request));
    }
}
