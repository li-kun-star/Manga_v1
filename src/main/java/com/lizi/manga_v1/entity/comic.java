package com.lizi.manga_v1.entity;

import java.time.LocalDateTime;

public class comic {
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

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
