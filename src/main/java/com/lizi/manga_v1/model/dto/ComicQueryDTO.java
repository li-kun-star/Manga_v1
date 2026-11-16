package com.lizi.manga_v1.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * 漫画列表查询入参。
 */
@Data
@Schema(description = "漫画列表查询入参")
public class ComicQueryDTO {

    @Schema(description = "关键词：模糊匹配漫画名", example = "海贼王")
    private String keyword;

    @Schema(description = "排序方式：default-默认上架顺序，chapters-desc-话数从多到少，chapters-asc-话数从少到多，title-按名称", example = "default")
    private String sortBy = "default";

    @Schema(description = "页码", example = "1")
    @Min(value = 1, message = "页码必须大于等于1")
    private Integer pageNum = 1;

    @Schema(description = "每页大小", example = "10")
    @Min(value = 1, message = "每页大小必须大于等于1")
    @Max(value = 100, message = "每页大小不能超过100")
    private Integer pageSize = 10;
}
