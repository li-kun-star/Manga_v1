package com.lizi.manga_v1.util;

import com.lizi.manga_v1.Exception.BusinessException;
import com.lizi.manga_v1.common.ErrorCode;

/**
 * 类别名称校验：类别名会作为对象存储 key 的一段，需禁止路径穿越字符。
 */
public final class CategoryValidator {

    private CategoryValidator() {
    }

    /**
     * 去除首尾空白，空字符串归一为 null。
     */
    public static String normalize(String name) {
        if (name == null) {
            return null;
        }
        String value = name.trim();
        return value.isEmpty() ? null : value;
    }

    /**
     * 校验并返回可写库的类别名：非空、长度不超过 50、不能包含路径保留字符。
     */
    public static String validate(String name) {
        String value = normalize(name);
        if (value == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "类别不能为空");
        }
        if (value.length() > 50) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "类别长度不能超过50");
        }
        if (value.contains("/") || value.contains("\\") || value.contains("..")
                || value.contains("?") || value.contains("#")) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "类别不能包含 /、\\、..、? 或 #");
        }
        return value;
    }
}
