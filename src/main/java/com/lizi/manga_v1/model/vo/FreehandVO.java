package com.lizi.manga_v1.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 手绘图信息出参。
 */
@Data
@Schema(description = "手绘图信息")
public class FreehandVO {

    @Schema(description = "手绘图 ID")
    private Long id;

    @Schema(description = "类别 ID")
    private Long categoryId;

    @Schema(description = "类别名称")
    private String category;

    @Schema(description = "用户 ID")
    private Long userId;

    @Schema(description = "图片地址")
    private String url;

    @Schema(description = "点赞数")
    private Integer likeCount;

    @Schema(description = "当前登录用户是否已点赞，游客为 false")
    private Boolean liked;

    @Schema(description = "上传用户信息")
    private FreehandUploaderVO uploader;
}
