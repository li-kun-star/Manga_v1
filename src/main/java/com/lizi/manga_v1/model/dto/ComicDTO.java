package com.lizi.manga_v1.model.dto;


import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.File;

@Data
@Schema(description = "漫画添加入参")
public class ComicDTO {

    /**标题---*/
    private String title;

    /**封面--*/
    private String cover;

    /**话数---*/
    private Integer totalChapters;

    /**排序字段---*/
    private Integer sort;
}
