package cn.csl.types.lock;

/**
 * 锁内要执行的代码。
 * <p>声明 {@code throws Throwable} 是为了让 AOP 切面能把目标方法的异常<b>原样透传</b>，
 * 不做包装 —— 调用方仍能按原始类型 catch 到。</p>
 * <p>业务代码请优先使用 {@code RedisLockTemplate#execute(String, java.util.function.Supplier)}
 * 或 {@code RedisLockTemplate#run(String, Runnable)}，那两个入口的调用点无需处理受检异常。</p>
 *
 * @param <T> 返回值类型
 */
@FunctionalInterface
public interface LockAction<T> {

    /**
     * 在持锁状态下执行
     *
     * @return 执行结果
     */
    T execute() throws Throwable;
}
