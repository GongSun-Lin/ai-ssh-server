package cn.csl.domain.common.adapter.port;

import cn.csl.types.lock.LockAction;
import cn.csl.types.lock.LockOptions;

import java.util.Collection;
import java.util.function.Supplier;

/**
 * 分布式锁端口。
 * <p>由 infrastructure 用 Redisson 实现，trigger 的 {@code @RedisLock} 切面只依赖本接口。</p>
 */
public interface DistributedLockPort {


    /**
     * 便捷入口（有返回值）：使用与 {@code @RedisLock} 一致的默认参数。
     * @param baseKey
     * @param userId
     * @param action
     * @return
     * @param <T>
     */
    <T> T execute(String baseKey, Long userId, Supplier<T> action);

    /**
     * 便捷入口（无返回值）。
     * @param baseKey
     * @param userId
     * @param action
     */
    void run(String baseKey, Long userId, Runnable action);

    /**
     * 便捷入口（无返回值）：使用 {@code @RedisLock} 一致的默认参数。
     * @param baseKey
     * @param userId
     * @param options
     * @param action
     * @throws Throwable 目标方法的异常原样透传
     */
    void run(String baseKey, Long userId, LockOptions options, Runnable action) throws Throwable;

    /**
     * 获取锁并执行临界区代码。
     *
     * @param baseKey 业务 key，<b>不含</b>全局前缀
     * @param userId  按用户加锁时的用户 id；不需要用户维度时传 {@code null}
     * @param options 加锁参数
     * @param action  锁内执行的代码
     * @param <T>     返回值类型
     * @return 执行结果
     * @throws Throwable 目标方法的异常原样透传
     */
    <T> T execute(String baseKey, Long userId, LockOptions options, LockAction<T> action) throws Throwable;


    /**
     * 联锁便捷入口（无返回值）。
     * @param baseKeys
     * @param userId
     * @param action
     * @throws Throwable 目标方法的异常原样透传
     */
    void runMulti(Collection<String> baseKeys, Long userId, Runnable action) throws Throwable;

    /**
     * 联锁便捷入口（有返回值）：使用默认参数。
     */
    <T> T executeMulti(Collection<String> baseKeys, Long userId, Supplier<T> action) throws Throwable;

    /**
     * 多键联锁：把多个锁作为原子整体获取与释放。
     *
     * @param baseKeys 业务 key 集合，<b>不含</b>全局前缀
     * @param userId   按用户加锁时的用户 id；不需要用户维度时传 {@code null}
     * @param options  加锁参数
     * @param action   锁内执行的代码
     * @param <T>      返回值类型
     * @return 执行结果
     * @throws Throwable 目标方法的异常原样透传
     */
    <T> T executeMulti(java.util.Collection<String> baseKeys, Long userId,
                       LockOptions options, LockAction<T> action) throws Throwable;
}
