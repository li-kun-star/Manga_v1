package com.lizi.manga_v1.service;

import com.lizi.manga_v1.model.dto.LikeToggleDTO;
import com.lizi.manga_v1.model.vo.LikeStatusVO;
import jakarta.servlet.http.HttpServletRequest;

/**
 * 点赞业务接口，图片与手绘图共用。
 */
public interface LikeService {

    /**
     * 切换当前用户对目标内容的点赞状态
     *
     * @param toggleDTO 目标类型与目标 ID
     * @param request   当前请求（取登录用户）
     * @return 操作后的点赞状态与点赞数
     */
    LikeStatusVO toggle(LikeToggleDTO toggleDTO, HttpServletRequest request);
}
