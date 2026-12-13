package com.yunlbd.flexboot4.common;

import com.yunlbd.flexboot4.common.exception.BusinessException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.io.IOException;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(BusinessException.class)
    public ApiResult<String> handleBusinessException(BusinessException e) {
        log.warn("Business error (code={}): {}", e.getCode(), e.getMessage());
        return ApiResult.error(e.getCode(), e.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiResult<String> handleMethodArgumentNotValidException(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(GlobalExceptionHandler::formatFieldError)
                .collect(Collectors.joining("; "));
        if (message.isBlank()) {
            message = "请求参数校验失败";
        }
        log.warn("Validation failed: {}", message);
        return ApiResult.error(HttpStatus.BAD_REQUEST.value(), message);
    }

    @ExceptionHandler(BindException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiResult<String> handleBindException(BindException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(GlobalExceptionHandler::formatFieldError)
                .collect(Collectors.joining("; "));
        if (message.isBlank()) {
            message = "请求参数绑定失败";
        }
        log.warn("Bind failed: {}", message);
        return ApiResult.error(HttpStatus.BAD_REQUEST.value(), message);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiResult<String> handleConstraintViolationException(ConstraintViolationException e) {
        String message = e.getConstraintViolations().stream()
                .map(ConstraintViolation::getMessage)
                .filter(m -> m != null && !m.isBlank())
                .collect(Collectors.joining("; "));
        if (message.isBlank()) {
            message = "请求参数约束校验失败";
        }
        log.warn("Constraint violation: {}", message);
        return ApiResult.error(HttpStatus.BAD_REQUEST.value(), message);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiResult<String> handleHttpMessageNotReadableException(HttpMessageNotReadableException e) {
        log.warn("Unreadable request body: {}", e.getMessage());
        return ApiResult.error(HttpStatus.BAD_REQUEST.value(), "请求体格式错误");
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiResult<String> handleMissingServletRequestParameterException(MissingServletRequestParameterException e) {
        log.warn("Missing request parameter: {}", e.getParameterName());
        return ApiResult.error(HttpStatus.BAD_REQUEST.value(), "缺少必要请求参数: " + e.getParameterName());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiResult<String> handleMethodArgumentTypeMismatchException(MethodArgumentTypeMismatchException e) {
        log.warn("Argument type mismatch: {}={}", e.getName(), e.getValue());
        return ApiResult.error(HttpStatus.BAD_REQUEST.value(), "请求参数类型错误: " + e.getName());
    }

    @ExceptionHandler(UnsupportedOperationException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiResult<String> handleUnsupportedOperationException(UnsupportedOperationException e) {
        log.warn("Unsupported operation: {}", e.getMessage());
        return ApiResult.error(HttpStatus.BAD_REQUEST.value(), e.getMessage());
    }

    @ExceptionHandler(AuthenticationException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public ApiResult<String> handleAuthenticationException(AuthenticationException e) {
        log.warn("Authentication failed: {}", e.getMessage());
        return ApiResult.error(401, "未认证或令牌无效/过期");
    }

    //@ExceptionHandler({AuthenticationException.class,SecurityException.class})
    //SecurityException（Java 基础类的 java.lang.SecurityException）不是 AuthenticationException 的子类，所以这种多异常声明不会生效。
    //得拆开写才可以
    @ExceptionHandler(SecurityException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public ApiResult<String> handleSecurityException(SecurityException e) {
        log.warn("Security exception: {}", e.getMessage());
        return ApiResult.error(401, "未认证或令牌无效/过期");
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ApiResult<String> handleBadCredentialsException(BadCredentialsException e) {
        log.warn("Login failed: {}", e.getMessage());
        return ApiResult.error("用户名或密码错误");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ApiResult<String> handleIllegalArgumentException(IllegalArgumentException e) {
        log.warn("Invalid Argument: {}", e.getMessage());
        return ApiResult.error(e.getMessage());
    }

    @ExceptionHandler(IllegalStateException.class)
    public ApiResult<String> handleIllegalStateException(IllegalStateException e) {
        log.warn("Invalid State: {}", e.getMessage());
        return ApiResult.error(e.getMessage());
    }

    @ExceptionHandler(AccessDeniedException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public ApiResult<String> handleAccessDeniedException(AccessDeniedException e) {
        log.warn("Access Denied: {}", e.getMessage());
        return ApiResult.error(403, "无权访问此资源");
    }

    @ExceptionHandler(IOException.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public ApiResult<String> handleIOException(IOException e) {
        log.error("IO Error", e);
        return ApiResult.error(500, "文件操作失败，请稍后重试");
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ApiResult<String>> handleResponseStatusException(ResponseStatusException e) {
        log.warn("Response status exception: {}", e.getReason());
        String message = e.getReason() == null || e.getReason().isBlank() ? e.getStatusCode().toString() : e.getReason();
        return ResponseEntity.status(e.getStatusCode())
                .body(ApiResult.error(e.getStatusCode().value(), message));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public void handleNoResourceFoundException(NoResourceFoundException e) {
        log.debug("Resource not found: {}", e.getResourcePath());
    }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public ApiResult<String> handleException(Exception e) {
        log.error("System Error", e);
        return ApiResult.error(HttpStatus.INTERNAL_SERVER_ERROR.value(), "系统内部错误，请稍后重试");
    }

    private static String formatFieldError(FieldError error) {
        String defaultMsg = error.getDefaultMessage();
        if (defaultMsg == null || defaultMsg.isBlank()) {
            return error.getField() + " 参数不合法";
        }
        return error.getField() + ": " + defaultMsg;
    }
}
