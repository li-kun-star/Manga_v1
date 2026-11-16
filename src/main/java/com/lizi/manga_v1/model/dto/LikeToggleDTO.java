package com.lizi.manga_v1.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import lombok.Data;

/**
 * 点赞 / 取消点赞入参。
 */
@Data
@Schema(description = "点赞切换入参")
public class LikeToggleDTO {

    @Schema(description = "目标类型：image / freehand", example = "image")
    @NotBlank(message = "点赞类型不能为空")
    @Pattern(regexp = "image|freehand", message = "点赞类型只支持 image 或 freehand")
    private String targetType;

    @Schema(description = "目标内容 ID", example = "1")
    @NotNull(message = "点赞目标不能为空")
    @Positive(message = "点赞目标ID必须大于0")
    private Long targetId;
}
