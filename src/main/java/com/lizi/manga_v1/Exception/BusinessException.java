package com.lizi.manga_v1.Exception;

import com.lizi.manga_v1.common.ErrorCode;
import lombok.Getter;

/**
 * 自定义业务异常
 */
@Getter // 使用 Lombok 自动生成 getCode 和 getMessage 方法
public class BusinessException extends RuntimeException {

    /**
     * 错误状态码（通常和 Result 里的 code 对应，默认 500 即可）
     */
    private final Integer code;


    /**
     * 构造方法二：传状态码和错误信息（适用于需要区分特定错误码的场景，比如 400 参数错误）
     * @param code 状态码
     * @param message 错误信息
     */
    public BusinessException(Integer code, String message) {
        super(message);
        this.code = code;
    }

    /**
     * 构造方法三：直接传错误码枚举，使用枚举自带的提示信息。
     * @param errorCode 错误码枚举
     */
    public BusinessException(ErrorCode errorCode) {
        this(errorCode.getCode(), errorCode.getMessage());
    }

    /**
     * 构造方法四：传错误码枚举和自定义提示信息。
     * @param errorCode 错误码枚举
     * @param message 错误信息
     */
    public BusinessException(ErrorCode errorCode, String message) {
        this(errorCode.getCode(), message);
    }
}