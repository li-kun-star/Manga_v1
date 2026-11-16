package com.lizi.manga_v1.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 手绘活动实体，对应 activity 表。
 */
@Data
public class Activity {

    /** 主键 ID */
    private Long id;

    /** 活动标题 */
    private String title;

    /** 一句话主题 */
    private String theme;

    /** 本期投稿类别，由管理员指定 */
    private String category;

    /** 活动封面直连地址 */
    private String coverUrl;

    /** 活动规则文案 */
    private String ruleText;

    /** 开始时间 */
    private LocalDateTime startTime;

    /** 截止时间 */
    private LocalDateTime endTime;

    /** 是否发布：1-展示 0-草稿 */
    private Integer published;

    /** 创建时间 */
    private LocalDateTime createTime;
}
