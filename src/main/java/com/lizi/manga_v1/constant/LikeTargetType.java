package com.lizi.manga_v1.constant;

import com.lizi.manga_v1.Exception.BusinessException;
import com.lizi.manga_v1.common.ErrorCode;
import lombok.Getter;

/**
 * 点赞目标类型，{@code code} 对应 like_record.target_type。
 */
@Getter
public enum LikeTargetType {

    IMAGE(1, "image"),
    FREEHAND(2, "freehand");

    private final int code;
    private final String key;

    LikeTargetType(int code, String key) {
        this.code = code;
        this.key = key;
    }

    /**
     * 按对外类型名解析枚举，不支持的类型按参数错误处理
     */
    public static LikeTargetType fromKey(String key) {
        for (LikeTargetType type : values()) {
            if (type.key.equals(key)) {
                return type;
            }
        }
        throw new BusinessException(ErrorCode.BAD_REQUEST, "不支持的点赞类型");
    }
}
