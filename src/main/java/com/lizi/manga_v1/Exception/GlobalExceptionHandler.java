package com.lizi.manga_v1.Exception;

import com.lizi.manga_v1.common.ErrorCode;
import com.lizi.manga_v1.common.Result;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mail.MailException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.Objects;

/**
 * 全局异常处理：统一响应体，并把异常映射为正确的 HTTP 状态码。
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    /**
     * 处理 @RequestBody 参数校验失败。
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Result<Void>> handleMethodArgumentNotValid(MethodArgumentNotValidException ex) {
        return handleBindException(ex);
    }

    /**
     * 处理查询参数 / 表单绑定失败。
     */
    @ExceptionHandler(BindException.class)
    public ResponseEntity<Result<Void>> handleBindException(BindException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(ErrorCode.BAD_REQUEST.getMessage());
        return build(HttpStatus.BAD_REQUEST, message);
    }

    /**
     * 处理方法参数上的约束校验失败（如 @Validated + @NotNull）。
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Result<Void>> handleConstraintViolation(ConstraintViolationException ex) {
        String message = ex.getConstraintViolations().stream()
                .map(ConstraintViolation::getMessage)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(ErrorCode.BAD_REQUEST.getMessage());
        return build(HttpStatus.BAD_REQUEST, message);
    }

    /**
     * 请求体不是合法 JSON，或字段类型无法反序列化。
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Result<Void>> handleMessageNotReadable(HttpMessageNotReadableException ex) {
        log.warn("请求体解析失败: {}", ex.getClass().getSimpleName());
        return build(HttpStatus.BAD_REQUEST, "请求体格式错误");
    }

    /**
     * 路径变量 / 查询参数类型不匹配。
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Result<Void>> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return build(HttpStatus.BAD_REQUEST, "参数 " + ex.getName() + " 类型不正确");
    }

    /**
     * 缺少必填请求参数。
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<Result<Void>> handleMissingParameter(MissingServletRequestParameterException ex) {
        return build(HttpStatus.BAD_REQUEST, "缺少参数: " + ex.getParameterName());
    }

    /**
     * 缺少 multipart 请求部分（例如未传 file）。
     */
    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<Result<Void>> handleMissingPart(MissingServletRequestPartException ex) {
        return build(HttpStatus.BAD_REQUEST, "缺少请求部分: " + ex.getRequestPartName());
    }

    /**
     * 上传文件超过大小限制。
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Result<Void>> handleMaxUploadSize(MaxUploadSizeExceededException ex) {
        log.warn("上传文件超过大小限制: maxUploadSize={}", ex.getMaxUploadSize());
        return build(HttpStatus.CONTENT_TOO_LARGE, "上传文件过大");
    }

    /**
     * 其他 multipart 解析失败。
     */
    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<Result<Void>> handleMultipart(MultipartException ex) {
        log.warn("multipart 请求解析失败: {}", ex.getClass().getSimpleName());
        return build(HttpStatus.BAD_REQUEST, "文件上传请求格式错误");
    }

    /**
     * 访问不存在的静态资源 / 接口。
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<Result<Void>> handleNoResourceFound(NoResourceFoundException ex) {
        return build(HttpStatus.NOT_FOUND, "接口不存在");
    }

    /**
     * 访问不存在的处理器（静态资源映射关闭时可能出现）。
     */
    @ExceptionHandler(NoHandlerFoundException.class)
    public ResponseEntity<Result<Void>> handleNoHandlerFound(NoHandlerFoundException ex) {
        return build(HttpStatus.NOT_FOUND, "接口不存在");
    }

    /**
     * 请求方法不支持。
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<Result<Void>> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex) {
        return build(HttpStatus.METHOD_NOT_ALLOWED, "请求方法不支持: " + ex.getMethod());
    }

    /**
     * Content-Type 不支持。
     */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<Result<Void>> handleMediaTypeNotSupported(HttpMediaTypeNotSupportedException ex) {
        return build(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "请求 Content-Type 不支持");
    }

    /**
     * 唯一键冲突，例如用户名 / 邮箱重复。
     */
    @ExceptionHandler(DuplicateKeyException.class)
    public ResponseEntity<Result<Void>> handleDuplicateKey(DuplicateKeyException ex) {
        log.warn("数据唯一性冲突: {}", ex.getClass().getSimpleName());
        return build(HttpStatus.CONFLICT, "数据已存在，请勿重复提交");
    }

    /**
     * 其他数据库完整性约束失败（非空、外键、字段超长等）。
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Result<Void>> handleDataIntegrityViolation(DataIntegrityViolationException ex) {
        log.warn("数据完整性校验失败: {}", ex.getClass().getSimpleName());
        return build(HttpStatus.BAD_REQUEST, "数据不合法或与现有数据冲突");
    }

    /**
     * 业务异常：code 为合法 HTTP 状态码时沿用，否则按 500 处理。
     */
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<Result<Void>> handleBusinessException(BusinessException e) {
        HttpStatus status = HttpStatus.resolve(e.getCode());
        if (status == null || !status.isError()) {
            status = HttpStatus.INTERNAL_SERVER_ERROR;
        }

        if (status.is5xxServerError()) {
            log.error("业务处理失败: code={}, message={}", e.getCode(), e.getMessage(), e);
        } else {
            log.warn("业务异常: code={}, message={}", e.getCode(), e.getMessage());
        }

        return build(status, e.getMessage());
    }

    /**
     * 邮件发送失败。
     */
    @ExceptionHandler(MailException.class)
    public ResponseEntity<Result<Void>> handleMailException(MailException e) {
        log.error("邮件发送失败", e);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "邮件发送失败，请稍后再试");
    }

    /**
     * 兜底处理。
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Result<Void>> handleException(Exception e) {
        log.error("系统异常", e);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "系统错误，请稍后重试");
    }

    private ResponseEntity<Result<Void>> build(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(Result.<Void>fail(status.value(), message));
    }
}
