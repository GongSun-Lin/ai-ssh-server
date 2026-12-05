package cn.csl.trigger.http.aop;

import cn.csl.domain.common.adapter.port.RateLimitPort;
import cn.csl.domain.user.model.entity.User;
import cn.csl.trigger.http.context.UserContext;
import cn.csl.types.annotation.RateLimit;
import cn.csl.types.enums.common.ResponseCode;
import cn.csl.types.enums.user.UserRoleEnum;
import cn.csl.types.exception.ThrowUtils;
import cn.csl.types.utils.HttpServletUtils;
import cn.csl.types.utils.NetUtils;
import cn.csl.types.utils.SpelUtils;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.time.Duration;

import static cn.csl.types.constant.RedisConstant.RATE_LIMIT_KEY_PREFIX;

/**
 * Redis 限流切面。
 * <p>只负责限速：超出速率抛 {@code TOO_MANY_REQUESTS}，不做降级、不写黑名单。
 * 被封禁的判断由 {@link CrawlerDetectAspect}（order +8，更外层）独立承担，
 * 两者职责不重叠。限流实现通过 {@link RateLimitPort} 注入。</p>
 */
@Aspect
@Component
@RequiredArgsConstructor
@Slf4j
@Order(Ordered.HIGHEST_PRECEDENCE + 9) // 先限流后上锁
public class RateLimitAspect {

    private final RateLimitPort rateLimitPort;

    @Around("@annotation(rateLimit)")
    public Object doInterceptor(ProceedingJoinPoint joinPoint, RateLimit rateLimit) throws Throwable {
        // 管理员豁免（adminExempt=false 时管理员同样受限流约束）
        User user = UserContext.getUser();
        if (rateLimit.adminExempt() && user != null
                && (UserRoleEnum.ADMIN.equals(user.getRole()) || UserRoleEnum.SUPER_ADMIN.equals(user.getRole()))) {
            return joinPoint.proceed();
        }

        // 1. 构建限流 key（含全局前缀 + 用户 / IP 维度）
        String key = buildKey(joinPoint, rateLimit);

        // 2. 执行限流检查（透传 maxWaitMs / permits）
        boolean allowed = rateLimitPort.tryAcquire(
                key,
                rateLimit.rate(),
                Duration.ofSeconds(rateLimit.intervalSeconds()),
                rateLimit.maxWaitMs(),
                rateLimit.permits()
        );

        // 3. 被限流 → 直接拒绝。要自定义响应体请在全局异常处理器里处理 TOO_MANY_REQUESTS
        if (!allowed) {
            log.warn("限流触发 key={}, rate={}/{}, perUser={}, maxWaitMs={}, permits={}",
                    key, rateLimit.rate(), rateLimit.intervalSeconds(),
                    rateLimit.perUser(), rateLimit.maxWaitMs(), rateLimit.permits());
            ThrowUtils.thrown(ResponseCode.TOO_MANY_REQUESTS, rateLimit.message());
        }

        // 4. 放行
        return joinPoint.proceed();
    }

    /**
     * 构建最终的 Redis 限流 key。
     * <p>最终格式：{@code {全局前缀}{baseKey}[:{userId}][:ip]}</p>
     */
    private String buildKey(ProceedingJoinPoint joinPoint, RateLimit rateLimit) {
        // 基础 key：注解指定值（支持 SpEL 动态解析）或默认「类全限定名.方法名」
        String baseKey = SpelUtils.parse(rateLimit.key(), joinPoint);
        if (StringUtils.isBlank(baseKey)) {
            MethodSignature signature = (MethodSignature) joinPoint.getSignature();
            baseKey = signature.getDeclaringTypeName() + "." + signature.getName();
        }

        String key = RATE_LIMIT_KEY_PREFIX + baseKey;

        // 用户维度
        Long userId = rateLimit.perUser() ? UserContext.getUserId() : null;
        if (userId != null) {
            key = key + ":" + userId;
        }

        // IP 维度：显式开启 perIp 时总是拼接；此外，perUser 已开启但拿不到用户（匿名流量）时
        // 也强制拼 IP。这里刻意不保留「不含任何维度」的降级分支 —— 那会让所有匿名用户共享
        // 同一份配额，一个匿名客户端就能耗尽所有人的额度，把限流保护变成 DoS 放大器。
        boolean needIp = rateLimit.perIp() || (rateLimit.perUser() && userId == null);
        if (needIp) {
            String ip = resolveClientIp();
            if (StringUtils.isNotBlank(ip)) {
                key = key + ":" + ip;
            } else {
                log.warn("需要 IP 维度但取不到客户端 IP（非 Web 上下文？），限流退化为全局，key={}", key);
            }
        }
        return key;
    }

    /**
     * 取当前请求的客户端 IP
     *
     * @return IP；非 Web 上下文（定时任务、MQ 消费等）返回 {@code null}
     */
    private String resolveClientIp() {
        HttpServletRequest request = HttpServletUtils.getCurrentRequest();
        return request == null ? null : NetUtils.getIpAddress(request);
    }
}
