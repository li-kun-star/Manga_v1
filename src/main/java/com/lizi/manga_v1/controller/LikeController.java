package com.lizi.manga_v1.controller;

import com.lizi.manga_v1.annotation.RequireLogin;
import com.lizi.manga_v1.common.Result;
import com.lizi.manga_v1.model.dto.LikeToggleDTO;
import com.lizi.manga_v1.model.vo.LikeStatusVO;
import com.lizi.manga_v1.service.LikeService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/like")
public class LikeController {

    @Resource
    private LikeService likeService;

    /**
     * 点赞 / 取消点赞（图片与手绘图共用，需登录）
     *
     * @param toggleDTO 目标类型与目标 ID
     * @param request   当前请求（取登录用户）
     * @return 操作后的点赞状态与点赞数
     */
    @RequireLogin
    @PostMapping("/toggle")
    public Result<LikeStatusVO> toggle(@Valid @RequestBody LikeToggleDTO toggleDTO,
                                       HttpServletRequest request) {
        return Result.success(likeService.toggle(toggleDTO, request));
    }
}
