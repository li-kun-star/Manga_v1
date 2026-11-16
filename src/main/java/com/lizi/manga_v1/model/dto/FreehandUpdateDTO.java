package com.lizi.manga_v1.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 手绘图信息更新入参。
 */
@Data
@Schema(description = "手绘图信息更新入参")
public class FreehandUpdateDTO {

    @Schema(description = "类别", example = "sketch")
    @NotBlank(message = "类别不能为空")
    @Size(max = 50, message = "类别长度不能超过50")
    private String category;
}
