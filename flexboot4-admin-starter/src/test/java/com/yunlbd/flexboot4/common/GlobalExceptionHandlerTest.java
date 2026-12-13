package com.yunlbd.flexboot4.common;

import com.yunlbd.flexboot4.common.exception.BusinessException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

import java.lang.reflect.Method;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void businessExceptionReturnsStructuredError() {
        ApiResult<String> result = handler.handleBusinessException(BusinessException.of(1001, "库存不足"));

        assertThat(result.getCode()).isEqualTo(1001);
        assertThat(result.getMessage()).isEqualTo("库存不足");
    }

    @Test
    void methodArgumentNotValidReturns400WithFieldDetails() throws Exception {
        BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "req");
        bindingResult.addError(new FieldError("req", "username", "不能为空"));
        Method method = GlobalExceptionHandlerTest.class.getDeclaredMethod("dummyEndpoint", String.class);
        MethodArgumentNotValidException ex = new MethodArgumentNotValidException(new MethodParameter(method, 0), bindingResult);

        ApiResult<String> result = handler.handleMethodArgumentNotValidException(ex);

        assertThat(result.getCode()).isEqualTo(400);
        assertThat(result.getMessage()).contains("username: 不能为空");
    }

    @Test
    @SuppressWarnings("unchecked")
    void constraintViolationReturns400() {
        ConstraintViolation<Object> violation = mock(ConstraintViolation.class);
        when(violation.getMessage()).thenReturn("页码必须大于0");

        ApiResult<String> result = handler.handleConstraintViolationException(
                new ConstraintViolationException(Set.of(violation))
        );

        assertThat(result.getCode()).isEqualTo(400);
        assertThat(result.getMessage()).isEqualTo("页码必须大于0");
    }

    @Test
    void catchAllExceptionDoesNotLeakInternalMessage() {
        ApiResult<String> result = handler.handleException(new RuntimeException("ERROR: relation \"secret_table\" does not exist"));

        assertThat(result.getCode()).isEqualTo(500);
        assertThat(result.getMessage()).isEqualTo("系统内部错误，请稍后重试");
        assertThat(result.getMessage()).doesNotContain("secret_table");
    }

    @Test
    void illegalStateExceptionReturnsBusinessError() {
        ApiResult<String> result = handler.handleIllegalStateException(
                new IllegalStateException("验证码不正确或已过期")
        );

        assertThat(result.getCode()).isEqualTo(-1);
        assertThat(result.getMessage()).isEqualTo("验证码不正确或已过期");
    }

    @Test
    void securityExceptionStillReturnsUnauthorizedError() {
        ApiResult<String> result = handler.handleSecurityException(new SecurityException("Invalid token"));

        assertThat(result.getCode()).isEqualTo(401);
        assertThat(result.getMessage()).isEqualTo("未认证或令牌无效/过期");
    }

    @SuppressWarnings("unused")
    private void dummyEndpoint(String req) {
    }
}
