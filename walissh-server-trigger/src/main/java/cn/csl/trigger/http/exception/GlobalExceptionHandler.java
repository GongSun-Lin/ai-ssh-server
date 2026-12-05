package cn.csl.trigger.http.exception;

import cn.dev33.satoken.exception.DisableServiceException;
import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.exception.NotRoleException;
import cn.dev33.satoken.exception.SaTokenContextException;
import cn.csl.types.exception.AgentException;
import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import cn.csl.types.common.BaseEnum;
import cn.csl.api.response.BaseResponse;
import cn.csl.types.enums.common.ResponseCode;
import cn.csl.types.exception.BusinessException;
import cn.csl.api.response.ResultUtils;
import io.swagger.v3.oas.annotations.Hidden;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * 全局异常处理器。
 * <p>属于 HTTP 入站适配器（trigger）：把领域/基础设施抛出的异常翻译成统一的
 * {@link BaseResponse}。异常模型本身（{@link BusinessException}、{@link ResponseCode}、
 * {@link BaseResponse}、{@link ResultUtils}）仍在 types 共享层。</p>
 */
@RestControllerAdvice
@Slf4j
@Hidden
public class GlobalExceptionHandler {

    /**
     * 处理业务异常，返回错误码和消息
     */
    @ExceptionHandler(BusinessException.class)
    public BaseResponse<?> businessExceptionHandler(BusinessException e) {
        log.error("BusinessException", e);
        return ResultUtils.error(e.getCode(), e.getMessage());
    }

    /**
     * 处理智能体异常，返回错误码和消息
     */
    @ExceptionHandler(AgentException.class)
    public BaseResponse<?> agentExceptionHandler(AgentException e) {
        log.error("AgentException", e);
        return ResultUtils.error(e.getCode(), e.getMessage());
    }

    /**
     * 捕获请求体反序列化异常（如枚举值非法、JSON 格式错误等）。
     * <p>Jackson 抛出的 {@link InvalidFormatException} 会被 Spring 包装为
     * {@link HttpMessageNotReadableException}，这里单独捕获并提取可读信息，
     * 返回参数错误而非笼统的系统错误。</p>
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public BaseResponse<?> httpMessageNotReadableExceptionHandler(HttpMessageNotReadableException e) {
        Throwable cause = e.getCause();
        // 针对 Jackson 枚举/类型转换失败，提取"合法值列表"等可读信息
        if (cause instanceof InvalidFormatException ife) {
            String targetField = ife.getPath().isEmpty() ? "未知字段" : ife.getPath().get(0).getFieldName();
            String invalidValue = String.valueOf(ife.getValue());
            String acceptedValues = "无";
            Object[] enumConstants = ife.getTargetType() != null && ife.getTargetType().isEnum()
                    ? ife.getTargetType().getEnumConstants()
                    : null;
            if (enumConstants != null) {
                acceptedValues = Arrays.stream(enumConstants)
                        .filter(BaseEnum.class::isInstance)
                        .map(enums -> {
                            BaseEnum<?> baseEnum = (BaseEnum<?>) enums;
                            return String.format("%s||%s", baseEnum.getText(), baseEnum.getValue());
                        })
                        .collect(Collectors.joining(", "));
            }
            String message = String.format("参数 %s 的值 '%s' 不合法，合法值为: %s",
                    targetField, invalidValue, acceptedValues);
            log.warn("参数反序列化失败: {}", message);
            return ResultUtils.error(ResponseCode.PARAMS_ERROR, message);
        }
        // 其他 JSON 解析错误（如格式错误）
        log.warn("请求体解析失败", e);
        return ResultUtils.error(ResponseCode.PARAMS_ERROR, "请求参数格式错误");
    }

    /**
     * 捕获请求体 Bean Validation 校验失败（@Valid）。
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public BaseResponse<?> methodArgumentNotValidExceptionHandler(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .collect(Collectors.joining("; "));
        if (message.isEmpty()) {
            message = ResponseCode.PARAMS_ERROR.getMessage();
        }
        log.warn("参数校验失败: {}", message);
        return ResultUtils.error(ResponseCode.PARAMS_ERROR, message);
    }

    /**
     * 捕获未预期的运行时异常
     */
    @ExceptionHandler(RuntimeException.class)
    public BaseResponse<?> runtimeExceptionHandler(RuntimeException e) {
        log.error("RuntimeException", e);
        return ResultUtils.error(ResponseCode.SYSTEM_ERROR, "系统错误");
    }

    /**
     * 无角色 / 无权限
     */
    @ExceptionHandler({NotRoleException.class, NotPermissionException.class})
    public BaseResponse<?> notRoleExceptionHandler(NotRoleException e) {
        log.error("NotRoleException or NotPermissionException", e);
        return ResultUtils.error(ResponseCode.NO_AUTH_ERROR, "无权限！");
    }

    /**
     * 未登录
     */
    @ExceptionHandler(NotLoginException.class)
    public BaseResponse<?> notLoginExceptionHandler(NotLoginException e) {
        log.error("NotLoginException", e);
        return ResultUtils.error(ResponseCode.NOT_LOGIN_ERROR, "未登录！");
    }

    /**
     * 账号被封禁
     */
    @ExceptionHandler(DisableServiceException.class)
    public BaseResponse<?> disableServiceExceptionHandler(DisableServiceException e) {
        log.error("DisableServiceException", e);
        return ResultUtils.error(ResponseCode.DISABLE_ACCOUNT_ERROR, "账号已经封禁！");
    }

    /**
     * Sa-Token 上下文异常（多出现在异步分发等非 Web 线程）
     */
    @ExceptionHandler(SaTokenContextException.class)
    public BaseResponse<?> saTokenContextExceptionHandler(SaTokenContextException e) {
        log.error("SaTokenContextException", e);
        return ResultUtils.error(ResponseCode.NOT_FOUND_ERROR, "请求路径不存在或服务异常");
    }
}
