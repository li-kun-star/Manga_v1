package com.lizi.manga_v1.service;

import com.lizi.manga_v1.common.PageResult;
import com.lizi.manga_v1.model.dto.ActivitySaveDTO;
import com.lizi.manga_v1.model.dto.ActivitySubmissionQueryDTO;
import com.lizi.manga_v1.model.vo.ActivitySubmissionVO;
import com.lizi.manga_v1.model.vo.ActivityVO;
import com.lizi.manga_v1.model.vo.VoteResultVO;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 手绘活动服务：活动读取、投稿、投票与后台配置。
 */
public interface ActivityService {

    /**
     * 当前活动：优先进行中的活动，没有则返回最近一期已发布活动
     */
    ActivityVO current(HttpServletRequest request);

    /**
     * 指定活动详情，仅已发布活动可见
     */
    ActivityVO detail(Long id, HttpServletRequest request);

    /**
     * 往期活动列表
     */
    List<ActivityVO> history();

    /**
     * 活动参赛作品分页列表
     */
    PageResult<ActivitySubmissionVO> submissions(Long activityId, ActivitySubmissionQueryDTO queryDTO,
                                                 HttpServletRequest request);

    /**
     * 投稿：上传手绘图并挂到当前活动，类别由活动统一指定
     */
    ActivitySubmissionVO submit(Long activityId, MultipartFile file, HttpServletRequest request);

    /**
     * 投票 / 取消投票 / 改投
     */
    VoteResultVO vote(Long activityId, Long submissionId, HttpServletRequest request);

    /**
     * 管理端活动列表（含草稿）
     */
    List<ActivityVO> adminList();

    ActivityVO create(ActivitySaveDTO saveDTO);

    ActivityVO update(Long id, ActivitySaveDTO saveDTO);

    /**
     * 后台上传活动封面，返回可直接访问的对象存储地址
     */
    String uploadCover(MultipartFile file);
}
