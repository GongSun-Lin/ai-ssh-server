package cn.csl.trigger.http.aop;

import cn.csl.domain.user.model.entity.User;
import cn.csl.trigger.http.context.UserContext;
import cn.csl.types.utils.HttpServletUtils;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;
import org.springframework.util.StopWatch;

import java.util.UUID;

/**
 * HTTP 请求响应日志切面。
 * <p>属于 trigger 的 Web 横切逻辑：切点是 Controller 方法，依赖当前请求和登录用户上下文。</p>
 */
@Aspect
@Component
@Slf4j
public class LogAspect {

    /**
     * 慢请求阈值（毫秒）
     */
    private static final long SLOW_THRESHOLD_MS = 1000;

    /**
     * 拦截所有 Controller 方法。
     * <p>使用 {@code ..} 兼容 trigger.http 下的子包，按 {@code *Controller} 命名约定匹配。</p>
     */ //排除 /api/v1/ssh/terminal/read 请求
    @Around("execution(* cn.csl.trigger.http..*Controller.*(..)) && !execution(* cn.csl.trigger.http..SshTerminalController.readFromTerminal(..))")
    public Object doAround(ProceedingJoinPoint point) throws Throwable {
        // 非 Web 上下文（如内部方法调用）：不记录请求日志，直接放行
        HttpServletRequest httpServletRequest = HttpServletUtils.getCurrentRequest();
        if (httpServletRequest == null) {
            return point.proceed();
        }

        StopWatch stopWatch = new StopWatch();
        stopWatch.start();

        User loginUser = UserContext.getUser();
        // 生成请求唯一 id
        String requestId = UUID.randomUUID().toString();
        String url = httpServletRequest.getRequestURI();
        // 获取请求参数
        Object[] args = point.getArgs();
        String reqParam = "[" + StringUtils.join(args, ", ") + "]";

        // 输出请求日志
        if (loginUser == null) {
            log.info("本次请求 start，id: {}, path: {}, ip: {}, params: {}",
                    requestId, url, httpServletRequest.getRemoteHost(), reqParam);
        } else {
            log.info("本次请求 start，id: {}, userId: {}, path: {}, ip: {}, params: {}",
                    requestId, loginUser.getId(), url, httpServletRequest.getRemoteHost(), reqParam);
        }

        // 执行原方法
        Object result = point.proceed();

        // 输出响应日志
        stopWatch.stop();
        long totalTimeMillis = stopWatch.getTotalTimeMillis();
        if (loginUser == null) {
            log.info("本次请求 request end, id: {}, cost: {}ms", requestId, totalTimeMillis);
        } else {
            log.info("本次请求 request end, id: {}, userId: {}, cost: {}ms",
                    requestId, loginUser.getId(), totalTimeMillis);
        }

        if (totalTimeMillis > SLOW_THRESHOLD_MS) {
            if (loginUser == null) {
                log.warn("⚠️ 本次请求耗时超过 {}ms，id: {}, path: {}, ip: {}",
                        SLOW_THRESHOLD_MS, requestId, url, httpServletRequest.getRemoteHost());
            } else {
                log.warn("⚠️ 本次请求耗时超过 {}ms，id: {}, userId: {}, path: {}, ip: {}",
                        SLOW_THRESHOLD_MS, requestId, loginUser.getId(), url, httpServletRequest.getRemoteHost());
            }
        }
        return result;
    }
}
