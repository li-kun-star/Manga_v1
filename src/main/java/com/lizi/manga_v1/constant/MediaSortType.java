package com.lizi.manga_v1.constant;

import lombok.Getter;

/**
 * 图片 / 手绘图列表排序方式。
 */
@Getter
public enum MediaSortType {

    LATEST("latest"),
    LIKES("likes");

    private final String key;

    MediaSortType(String key) {
        this.key = key;
    }

    /**
     * 解析排序参数，未知或空值统一回退到最新
     */
    public static MediaSortType fromKey(String key) {
        for (MediaSortType type : values()) {
            if (type.key.equals(key)) {
                return type;
            }
        }
        return LATEST;
    }
}
