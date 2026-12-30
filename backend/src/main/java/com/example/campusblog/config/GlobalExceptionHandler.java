package com.example.campusblog.config;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.dao.DataAccessException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.HashMap;
import java.util.Map;

/**
 * 全局异常处理（v2.5.0 规范状态码）：
 * 接口不存在 404、方法不支持 405、参数缺失/类型错误/请求体不可读 400、
 * 表单校验 400、上传超限 400；业务 RuntimeException 保持 200+success=false
 * （兼容既有前端判断）；其余未知异常 500 且不泄漏内部细节。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * 异常信息脱敏（v3.1.0）：业务异常的中文提示可回前端；含 SQL/MyBatis/表结构/
     * 异常类名等内部细节的一律替换为友好提示，原文只进服务端日志。
     */
    public static String safeMessage(String message) {
        if (message == null || message.isBlank()) {
            return "操作失败，请稍后再试";
        }
        String lower = message.toLowerCase();
        String[] internalMarkers = {"sql", "mybatis", "jdbc", "duplicate entry", "foreign key",
                "exception", "constraint", "table", "column", "syntax", "mapper",
                "preparedstatement", "connection", "at com.", "at java.", "org.springframework",
                "org.apache", "com.mysql", "cannot be null", "data too long", "unknown column"};
        for (String marker : internalMarkers) {
            if (lower.contains(marker)) {
                return "操作失败，请稍后再试";
            }
        }
        return message.length() > 200 ? "操作失败，请稍后再试" : message;
    }


    private ResponseEntity<Map<String, Object>> body(HttpStatus status, String message) {
        Map<String, Object> result = new HashMap<>();
        result.put("success", false);
        result.put("message", message);
        return ResponseEntity.status(status).body(result);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<Map<String, Object>> handleNotFound(NoResourceFoundException e) {
        return body(HttpStatus.NOT_FOUND, "接口不存在");
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<Map<String, Object>> handleMethodNotSupported(
            HttpRequestMethodNotSupportedException e) {
        return body(HttpStatus.METHOD_NOT_ALLOWED, "请求方法不支持");
    }

    @ExceptionHandler({MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class,
            HttpMessageNotReadableException.class,
            HttpMediaTypeNotSupportedException.class})
    public ResponseEntity<Map<String, Object>> handleBadRequest(Exception e) {
        String message = "请求参数不正确";
        if (e instanceof MissingServletRequestParameterException missing) {
            message = "缺少参数 " + missing.getParameterName();
        } else if (e instanceof MethodArgumentTypeMismatchException mismatch) {
            message = "参数 " + mismatch.getName() + " 格式不正确";
        }
        return body(HttpStatus.BAD_REQUEST, message);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(MethodArgumentNotValidException ex) {
        Map<String, Object> result = new HashMap<>();
        Map<String, String> errors = new HashMap<>();
        ex.getBindingResult().getAllErrors().forEach((error) -> {
            if (error instanceof FieldError fieldError) {
                errors.put(fieldError.getField(), error.getDefaultMessage());
            }
        });
        result.put("success", false);
        result.put("message", "表单验证失败");
        result.put("errors", errors);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(result);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, Object>> handleMaxUploadSizeExceededException(
            MaxUploadSizeExceededException e) {
        return body(HttpStatus.BAD_REQUEST, "上传文件大小超过限制（视频技术上限2GB）");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleIllegalArgumentException(
            IllegalArgumentException e) {
        return body(HttpStatus.BAD_REQUEST, safeMessage(e.getMessage()));
    }

    /** 上传缺 file 字段（v3.1.0）：此前落到未知异常返回 500，现明确 400 */
    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<Map<String, Object>> handleMissingPart(
            MissingServletRequestPartException e) {
        return body(HttpStatus.BAD_REQUEST, "缺少上传文件，请选择文件后再上传");
    }

    /** 数据库异常（v3.1.0）：SQL 原文只进日志，前端只见友好提示 */
    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<Map<String, Object>> handleDataAccess(DataAccessException e) {
        log.error("数据库操作失败", e);
        return body(HttpStatus.OK, "操作失败，请稍后再试");
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<Map<String, Object>> handleRuntimeException(RuntimeException e) {
        String safe = safeMessage(e.getMessage());
        if (!safe.equals(e.getMessage())) {
            log.error("业务异常（已脱敏返回前端）", e);
        }
        Map<String, Object> result = new HashMap<>();
        result.put("success", false);
        result.put("message", safe);
        return ResponseEntity.ok(result);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleException(Exception e) {
        log.error("未知异常", e);
        return body(HttpStatus.INTERNAL_SERVER_ERROR, "服务器内部错误");
    }
}
