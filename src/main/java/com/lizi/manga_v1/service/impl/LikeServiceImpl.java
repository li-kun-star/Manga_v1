package com.lizi.manga_v1.service.impl;

import com.lizi.manga_v1.Exception.BusinessException;
import com.lizi.manga_v1.common.ErrorCode;
import com.lizi.manga_v1.constant.LikeTargetType;
import com.lizi.manga_v1.entity.Freehand;
import com.lizi.manga_v1.entity.Image;
import com.lizi.manga_v1.mapper.FreehandMapper;
import com.lizi.manga_v1.mapper.ImageMapper;
import com.lizi.manga_v1.mapper.LikeRecordMapper;
import com.lizi.manga_v1.model.dto.LikeToggleDTO;
import com.lizi.manga_v1.model.vo.LikeStatusVO;
import com.lizi.manga_v1.model.vo.UserVO;
import com.lizi.manga_v1.service.LikeService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.lizi.manga_v1.constant.RedisConstants.USER_LOGIN_STATE;

@Service
public class LikeServiceImpl implements LikeService {

    @Resource
    private LikeRecordMapper likeRecordMapper;

    @Resource
    private ImageMapper imageMapper;

    @Resource
    private FreehandMapper freehandMapper;

    @Override
    @Transactional
    public LikeStatusVO toggle(LikeToggleDTO toggleDTO, HttpServletRequest request) {
        Long userId = getCurrentUserId(request);
        LikeTargetType targetType = LikeTargetType.fromKey(toggleDTO.getTargetType());
        Long targetId = toggleDTO.getTargetId();

        // 校验目标存在，避免给已删除内容写入点赞记录
        readLikeCount(targetType, targetId);

        boolean liked;
        if (likeRecordMapper.exists(userId, targetType.getCode(), targetId)) {
            if (likeRecordMapper.delete(userId, targetType.getCode(), targetId) > 0) {
                changeLikeCount(targetType, targetId, -1);
            }
            liked = false;
        } else {
            if (likeRecordMapper.insertIgnore(userId, targetType.getCode(), targetId) > 0) {
                changeLikeCount(targetType, targetId, 1);
            }
            liked = true;
        }
        return new LikeStatusVO(liked, readLikeCount(targetType, targetId));
    }

    /**
     * 读取目标当前点赞数，目标不存在时按 404 处理
     */
    private long readLikeCount(LikeTargetType targetType, Long targetId) {
        Integer likeCount = switch (targetType) {
            case IMAGE -> {
                Image image = imageMapper.getById(targetId);
                if (image == null) {
                    throw new BusinessException(ErrorCode.NOT_FOUND, "图片不存在");
                }
                yield image.getLikeCount();
            }
            case FREEHAND -> {
                Freehand freehand = freehandMapper.getById(targetId);
                if (freehand == null) {
                    throw new BusinessException(ErrorCode.NOT_FOUND, "手绘图不存在");
                }
                yield freehand.getLikeCount();
            }
        };
        return likeCount == null ? 0L : likeCount.longValue();
    }

    private void changeLikeCount(LikeTargetType targetType, Long targetId, int delta) {
        boolean increase = delta > 0;
        if (targetType == LikeTargetType.IMAGE) {
            if (increase) {
                imageMapper.increaseLikeCount(targetId);
            } else {
                imageMapper.decreaseLikeCount(targetId);
            }
        } else {
            if (increase) {
                freehandMapper.increaseLikeCount(targetId);
            } else {
                freehandMapper.decreaseLikeCount(targetId);
            }
        }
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
