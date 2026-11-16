package com.lizi.manga_v1.entity;

import lombok.Data;

/**
 * 手绘图表实体，对应 rustfs 的 freehand bucket。
 */
@Data
public class Freehand {
    /** 主键 ID */
    private Long id;

    /** 类别 ID */
    private Long categoryId;

    /** 用户 ID */
    private Long userId;

    /** 图片地址 */
    private String url;

    /** 点赞数 */
    private Integer likeCount;

    /** 类别名称，仅查询时由 JOIN 填充 */
    private String categoryName;
}
