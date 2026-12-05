package cn.csl.trigger.http.aop;

import cn.csl.domain.common.adapter.port.DistributedLockPort;
import cn.csl.trigger.http.context.UserContext;
import cn.csl.types.annotation.RedisLock;
import cn.csl.types.enums.common.ResponseCode;
import cn.csl.types.exception.ThrowUtils;
import cn.csl.types.lock.LockOptions;
import cn.csl.types.utils.SpelUtils;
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

/**
 * Redis 分布式锁切面。
 * <p>只依赖 {@link DistributedLockPort}，具体 Redisson 实现位于 infrastructure。</p>
 */
@Aspect
@Component
@RequiredArgsConstructor
@Slf4j
@Order(Ordered.HIGHEST_PRECEDENCE + 10) // 让锁包住事务执行，解决并发安全
public class RedisLockAspect {

    private final DistributedLockPort distributedLockPort;

    @Around("@annotation(redisLock)")
    public Object tryLock(ProceedingJoinPoint joinPoint, RedisLock redisLock) throws Throwable {
        // 注解属性 → 端口参数。baseKey 的 SpEL 解析属于切面职责；
        // 全局前缀与用户维度由 infrastructure 的 key 构造器统一施加。
        String baseKey = resolveBaseKey(joinPoint, redisLock);

        Long userId = null;
        if (redisLock.perUser()) {
            userId = UserContext.getUserId();
            // 拿不到用户时直接失败，绝不降级成全局锁
            ThrowUtils.throwIf(userId == null, ResponseCode.NOT_LOGIN_ERROR, "请先登录");
        }

        return distributedLockPort.execute(
                baseKey,
                userId,
                LockOptions.from(redisLock),
                joinPoint::proceed);
    }

    /**
     * 解析注解上的 SpEL 表达式，得到未加前缀、未拼用户的 baseKey。
     * <p>表达式结果为空时兜底为「类全限定名.方法名」。</p>
     */
    private String resolveBaseKey(ProceedingJoinPoint joinPoint, RedisLock redisLock) {
        String baseKey = SpelUtils.parse(redisLock.key(), joinPoint);
        if (StringUtils.isBlank(baseKey)) {
            MethodSignature signature = (MethodSignature) joinPoint.getSignature();
            baseKey = signature.getDeclaringTypeName() + "." + signature.getName();
        }
        return baseKey;
    }
}
