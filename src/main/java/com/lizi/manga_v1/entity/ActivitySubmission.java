package com.lizi.manga_v1.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 活动参赛作品实体，对应 activity_submission 表。
 */
@Data
public class ActivitySubmission {

    /** 主键 ID */
    private Long id;

    /** 活动 ID */
    private Long activityId;

    /** 手绘图 ID */
    private Long freehandId;

    /** 投稿用户 ID */
    private Long userId;

    /** 活动票数 */
    private Integer voteCount;

    /** 投稿时间 */
    private LocalDateTime createTime;

    /** 手绘图地址，仅查询时由 JOIN 填充 */
    private String url;

    /** 手绘图类别名称，仅查询时由 JOIN 填充 */
    private String category;

    /** 投稿用户昵称，仅查询时由 JOIN 填充 */
    private String nickname;

    /** 投稿用户头像，仅查询时由 JOIN 填充 */
    private String avatar;
}
