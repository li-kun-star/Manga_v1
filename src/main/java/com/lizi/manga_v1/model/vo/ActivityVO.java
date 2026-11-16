package com.lizi.manga_v1.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 活动信息出参。
 */
@Data
@Schema(description = "活动信息")
public class ActivityVO {

    @Schema(description = "活动 ID")
    private Long id;

    @Schema(description = "活动标题")
    private String title;

    @Schema(description = "一句话主题")
    private String theme;

    @Schema(description = "本期投稿类别")
    private String category;

    @Schema(description = "活动封面地址")
    private String coverUrl;

    @Schema(description = "活动规则文案")
    private String ruleText;

    @Schema(description = "开始时间")
    private LocalDateTime startTime;

    @Schema(description = "截止时间")
    private LocalDateTime endTime;

    @Schema(description = "活动状态：upcoming / active / ended")
    private String status;

    @Schema(description = "是否发布：1-展示 0-草稿")
    private Integer published;

    @Schema(description = "参赛作品数")
    private Long submissionCount;

    @Schema(description = "活动总票数")
    private Long voteCount;

    @Schema(description = "当前用户在本活动的参赛作品 ID，未投稿为 null")
    private Long mySubmissionId;

    @Schema(description = "当前用户票投给的参赛作品 ID，未投票为 null")
    private Long myVoteSubmissionId;
}
