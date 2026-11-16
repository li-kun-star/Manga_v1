package com.lizi.manga_v1.entity;

import lombok.Data;

/**
 * 类别表实体，image / freehand 各自对应一张结构相同的类别表。
 */
@Data
public class Category {
    /** 主键 ID */
    private Long id;

    /** 类别名称 */
    private String name;
}
