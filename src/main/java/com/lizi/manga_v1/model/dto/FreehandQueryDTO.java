package com.lizi.manga_v1.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import lombok.Data;

/**
 * 手绘图列表查询入参。
 */
@Data
@Schema(description = "手绘图列表查询入参")
public class FreehandQueryDTO {

    @Schema(description = "类别 ID，不传则查全部", example = "1")
    @Positive(message = "类别ID必须大于0")
    private Long categoryId;

    @Schema(description = "页码", example = "1")
    @Min(value = 1, message = "页码必须大于等于1")
    private Integer pageNum = 1;

    @Schema(description = "每页大小", example = "10")
    @Min(value = 1, message = "每页大小必须大于等于1")
    @Max(value = 100, message = "每页大小不能超过100")
    private Integer pageSize = 10;

    @Schema(description = "排序方式：latest-最新（默认） / likes-点赞最多", example = "latest")
    private String sort;
}
