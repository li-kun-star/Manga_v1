package com.lizi.manga_v1.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 活动新增 / 修改入参（管理端）。
 */
@Data
@Schema(description = "活动保存入参")
public class ActivitySaveDTO {

    @Schema(description = "活动标题", example = "夏日祭手绘大赛")
    @NotBlank(message = "活动标题不能为空")
    @Size(max = 60, message = "活动标题不能超过60个字符")
    private String title;

    @Schema(description = "一句话主题", example = "画出你心里的夏天")
    @Size(max = 120, message = "活动主题不能超过120个字符")
    private String theme;

    @Schema(description = "本期投稿类别，用户投稿时无需填写", example = "手绘")
    @NotBlank(message = "投稿类别不能为空")
    @Size(max = 50, message = "投稿类别不能超过50个字符")
    private String category;

    @Schema(description = "活动封面地址，先调用封面上传接口获取")
    @Size(max = 512, message = "封面地址过长")
    private String coverUrl;

    @Schema(description = "活动规则文案")
    private String ruleText;

    @Schema(description = "开始时间", example = "2026-11-16T10:00:00")
    @NotNull(message = "开始时间不能为空")
    private LocalDateTime startTime;

    @Schema(description = "截止时间", example = "2026-11-30T23:59:59")
    @NotNull(message = "截止时间不能为空")
    private LocalDateTime endTime;

    @Schema(description = "是否发布：true-展示 false-草稿", example = "true")
    private Boolean published;
}
