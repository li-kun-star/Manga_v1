package com.lizi.manga_v1.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

public class ComicVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**ID 主键--*/
    private Long id;

    /**标题---*/
    private String title;

    /**封面--*/
    private String cover;

    /**话数---*/
    private Integer totalChapters;

    /**排序字段---*/
    private Integer sort;

    /**删除字段---*/
    private Integer isDelete;

}
