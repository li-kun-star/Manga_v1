package com.lizi.manga_v1.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 点赞操作后的最新状态。
 */
@Data
@Schema(description = "点赞状态")
public class LikeStatusVO {

    @Schema(description = "当前用户是否已点赞")
    private boolean liked;

    @Schema(description = "最新点赞数")
    private long likeCount;

    public LikeStatusVO(boolean liked, long likeCount) {
        this.liked = liked;
        this.likeCount = likeCount;
    }
}
