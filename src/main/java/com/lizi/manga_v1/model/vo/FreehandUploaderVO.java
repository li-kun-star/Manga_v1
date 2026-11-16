package com.lizi.manga_v1.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 手绘图上传统信息出参。
 */
@Data
@Schema(description = "手绘图上传统信息")
public class FreehandUploaderVO {

    @Schema(description = "用户 ID")
    private Long id;

    @Schema(description = "昵称")
    private String nickname;

    @Schema(description = "头像地址")
    private String avatar;
}
