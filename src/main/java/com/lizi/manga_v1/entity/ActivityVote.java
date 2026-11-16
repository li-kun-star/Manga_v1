package com.lizi.manga_v1.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 活动投票实体，对应 activity_vote 表。
 */
@Data
public class ActivityVote {

    /** 主键 ID */
    private Long id;

    /** 活动 ID */
    private Long activityId;

    /** 参赛作品 ID */
    private Long submissionId;

    /** 投票用户 ID */
    private Long userId;

    /** 投票时间 */
    private LocalDateTime createTime;
}
