package com.lizi.manga_v1.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 类别信息出参。
 */
@Data
@Schema(description = "类别信息")
public class CategoryVO {

    @Schema(description = "类别 ID")
    private Long id;

    @Schema(description = "类别名称")
    private String name;
}
