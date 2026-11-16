package com.lizi.manga_v1.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 活动参赛作品出参。
 */
@Data
@Schema(description = "活动参赛作品")
public class ActivitySubmissionVO {

    @Schema(description = "参赛作品 ID")
    private Long id;

    @Schema(description = "手绘图 ID")
    private Long freehandId;

    @Schema(description = "投稿用户 ID")
    private Long userId;

    @Schema(description = "投稿用户昵称")
    private String nickname;

    @Schema(description = "投稿用户头像")
    private String avatar;

    @Schema(description = "手绘图地址")
    private String url;

    @Schema(description = "手绘图类别")
    private String category;

    @Schema(description = "活动票数")
    private Integer voteCount;

    @Schema(description = "投稿时间")
    private LocalDateTime submittedAt;

    @Schema(description = "当前用户是否已投给这件作品")
    private Boolean votedByMe;

    @Schema(description = "当前用户是否为作者")
    private Boolean mine;
}
