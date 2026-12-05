package cn.csl.infrastructure.redis.lock;

import cn.csl.domain.common.adapter.port.DistributedLockPort;
import cn.csl.types.enums.common.ResponseCode;
import cn.csl.types.exception.ThrowUtils;
import cn.csl.types.lock.LockAction;
import cn.csl.types.lock.LockOptions;
import cn.csl.types.lock.RedisLockType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Collection;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * Redis 锁编程式模板，同时作为 {@link DistributedLockPort} 的实现。
 * <p>{@code @RedisLock} 只能包住整个方法，且 self-invocation 不走代理，所以「想把锁范围缩小到
 * 某几行」在注解体系里没有正解。模板提供第二个入口，与注解<b>共用</b>同一份 key 构造逻辑
 * （{@link RedisLockKeyBuilder}）和同一份加锁/释放逻辑。</p>
 *
 * <p><b>使用注意：</b></p>
 * <ol>
 *   <li><b>事务必须写在锁里面</b>：{@code execute(key, userId, () -> transactionTemplate.execute(...))}。
 *       反过来（事务在外、锁在内）会在事务提交前就放锁，等于没锁。</li>
 *   <li><b>同一个 key 的 lockType 必须与注解保持一致</b>：不同锁类型在 Redisson 里是不同实现、
 *       不同的 Redis 数据结构，同一 key 上混用不保证互斥。</li>
 *   <li><b>baseKey 不要自带全局前缀</b>，前缀由 {@link RedisLockKeyBuilder} 统一施加。</li>
 * </ol>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RedisLockTemplate implements DistributedLockPort {

    private final RedisLockFactory redisLockFactory;
    private final RedisLockKeyBuilder keyBuilder;

    // ==================== 单键 ====================

    /**
     * 便捷入口（有返回值）：使用与 {@code @RedisLock} 一致的默认参数。
     */
    @Override
    public <T> T execute(String baseKey, Long userId, Supplier<T> action) {
        // userId 非空即视为按用户加锁，与注解的 perUser 语义保持一致
        return unwrap(() -> execute(baseKey, userId, LockOptions.withUser(userId != null), action::get));
    }

    /**
     * 便捷入口（无返回值）。
     * <p>刻意不重载成 {@code execute}：{@code () -> list.add(x)} 这类表达式 lambda 同时兼容
     * {@link Runnable} 与 {@link Supplier}，同名重载会让这类调用点编译歧义。</p>
     */
    @Override
    public void run(String baseKey, Long userId, Runnable action) {
        execute(baseKey, userId, () -> {
            action.run();
            return null;
        });
    }

    /**
     * 便捷入口（无返回值）：完整参数。
     */
    @Override
    public void run(String baseKey, Long userId, LockOptions options, Runnable action) throws Throwable {
        execute(baseKey, userId, options, () -> {
            action.run();
            return null;
        });
    }

    /**
     * 通用入口：完整参数，且允许任意 Throwable —— AOP 切面走这个，
     * 保证目标方法的异常类型不被包装、原样穿透。
     */
    @Override
    public <T> T execute(String baseKey, Long userId, LockOptions options, LockAction<T> action)
            throws Throwable {
        // perUser 为 true 时必须有用户 id，绝不降级成全局锁；为 false 时忽略传入的 userId
        Long effectiveUserId = options.isPerUser() ? userId : null;
        ThrowUtils.throwIf(options.isPerUser() && effectiveUserId == null,
                ResponseCode.NOT_LOGIN_ERROR, "请先登录");

        // 唯一的 key 拼接点：前缀与用户维度由 keyBuilder 统一施加，与注解式完全同源
        String key = keyBuilder.build(baseKey, effectiveUserId);
        RLock lock = redisLockFactory.getLock(
                options.getLockType() == null ? RedisLockType.RE_ENTRANT_LOCK : options.getLockType(), key);
        return doExecute(lock, key, options, action);
    }

    // ==================== 联锁（多键） ====================

    /**
     * 联锁便捷入口（有返回值）：使用默认参数。
     */
    @Override
    public <T> T executeMulti(Collection<String> baseKeys, Long userId, Supplier<T> action) {
        // userId 非空即视为按用户加锁，与注解的 perUser 语义保持一致
        return unwrap(() -> executeMulti(baseKeys, userId, LockOptions.withUser(userId != null), action::get));
    }

    /**
     * 联锁便捷入口（无返回值）。
     */
    @Override
    public void runMulti(Collection<String> baseKeys, Long userId, Runnable action) {
        executeMulti(baseKeys, userId, () -> {
            action.run();
            return null;
        });
    }

    /**
     * 联锁通用入口：把多个锁作为<b>原子整体</b>获取 —— 要么全部拿到，要么一个都不拿。
     * <p>子锁按 key 排序后再获取，因此无论调用点传入什么顺序，实际加锁顺序都一致。</p>
     *
     * @param baseKeys 业务 key 集合，不含全局前缀；重复的 key 会被去重
     * @param userId   按用户加锁时的用户 id；不需要用户维度时传 {@code null}
     * @param options  加锁参数
     * @param action   锁内执行的代码
     * @return 执行结果
     */
    @Override
    public <T> T executeMulti(Collection<String> baseKeys, Long userId,
                              LockOptions options, LockAction<T> action) throws Throwable {
        ThrowUtils.throwIf(baseKeys == null || baseKeys.isEmpty(),
                ResponseCode.PARAMS_ERROR, "联锁至少需要一个 key");

        // perUser 为 true 时必须有用户 id，绝不降级成全局锁；为 false 时忽略传入的 userId
        Long effectiveUserId = options.isPerUser() ? userId : null;
        ThrowUtils.throwIf(options.isPerUser() && effectiveUserId == null,
                ResponseCode.NOT_LOGIN_ERROR, "请先登录");

        // 排序 + 去重：让所有调用点以同一顺序加锁，把「A→B 与 B→A 互相死锁」这个隐患从
        // 每个调用点收回到框架内部。
        String[] keys = baseKeys.stream()
                .map(baseKey -> keyBuilder.build(baseKey, effectiveUserId))
                .distinct()
                .sorted()
                .toArray(String[]::new);
        RLock[] locks = Arrays.stream(keys)
                .map(key -> redisLockFactory.getLock(
                        options.getLockType() == null ? RedisLockType.RE_ENTRANT_LOCK : options.getLockType(), key))
                .toArray(RLock[]::new);
        return doExecute(redisLockFactory.getMultiLock(locks), String.join(", ", keys), options, action);
    }

    // ==================== 公共执行骨架 ====================

    /**
     * 加锁 → 执行 → 释放，<b>唯一实现</b>。单键与联锁都走这里，释放行为因此天然一致。
     */
    private <T> T doExecute(RLock lock, String key, LockOptions options, LockAction<T> action) throws Throwable {
        // 是否已持有锁：把 tryLock 的结果记在本地标志位上，替代 finally 里的
        // lock.isHeldByCurrentThread()（那是一次多余的 Redis 网络往返）。
        boolean isLocked = false;
        boolean restoreInterrupt = false;
        try {
            // waitTime = 0 表示只试一次，> 0 表示最多等待这么久；leaseTime = -1 走看门狗续期
            isLocked = lock.tryLock(
                    options.getWaitTime(),
                    options.getLeaseTime(),
                    options.getTimeUnit() == null ? TimeUnit.SECONDS : options.getTimeUnit());
            if (!isLocked) {
                log.warn("获取锁失败，key={}", key);
                ThrowUtils.thrown(ResponseCode.OPERATION_ERROR, options.getFailMessage());
            }
            return action.execute();
        } catch (InterruptedException e) {
            // 恢复中断状态的动作推迟到解锁之后，避免中断标志干扰 unlock 的 Redis 调用
            restoreInterrupt = true;
            throw e;
        } finally {
            // 只有本次调用真正拿到过锁才解锁，整体 try-catch 避免释放异常覆盖业务异常。
            if (isLocked && lock.isHeldByCurrentThread()) {
                try {
                    lock.unlock();
                } catch (Exception e) {
                    log.warn("释放锁异常，key={}", key, e);
                }
            }
            if (restoreInterrupt) {
                Thread.currentThread().interrupt();   // 解锁之后再恢复，中断信号也不丢
            }
        }
    }

    /**
     * 把 {@code throws Throwable} 的通用入口适配成调用点无需处理受检异常的便捷入口。
     */
    private <T> T unwrap(LockAction<T> action) {
        try {
            return action.execute();
        } catch (RuntimeException | Error e) {
            throw e;   // 业务异常 / Error 原样透传
        } catch (Throwable e) {
            throw new IllegalStateException("不应到达：传入的 Supplier/Runnable 不会抛出受检异常", e);
        }
    }
}
