package cn.csl.types.lock;

import cn.csl.types.annotation.RedisLock;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.concurrent.TimeUnit;

/**
 * 编程式加锁参数，与 {@link RedisLock} 的属性一一对应。
 * <p>{@link #from(RedisLock)} 在运行时从注解实例读取，{@link #defaults()} /
 * {@link #withUser(boolean)} 则直接复用 {@link RedisLock} 上的默认值常量 ——
 * 两条路径的默认值<b>只有一份定义</b>，调整注解默认值时不会漏掉编程式入口。</p>
 */
@Builder
@Data
@AllArgsConstructor
@NoArgsConstructor
public class LockOptions {

    /**
     * 等待时间；{@code 0} 表示只尝试一次
     */
    @Builder.Default
    private long waitTime = RedisLock.DEFAULT_WAIT_TIME;

    /**
     * 锁超时时间；{@code -1} 走看门狗续期
     */
    @Builder.Default
    private long leaseTime = RedisLock.DEFAULT_LEASE_TIME;

    /**
     * 时间单位
     */
    @Builder.Default
    private TimeUnit timeUnit = TimeUnit.SECONDS;

    /**
     * 锁类型
     */
    @Builder.Default
    private RedisLockType lockType = RedisLockType.RE_ENTRANT_LOCK;

    /**
     * 是否在 key 后拼接当前登录用户 ID
     */
    @Builder.Default
    private boolean perUser = false;

    /**
     * 抢锁失败时的提示信息
     */
    @Builder.Default
    private String failMessage = RedisLock.DEFAULT_FAIL_MESSAGE;

    /**
     * 与 {@code @RedisLock} 一致的默认参数，供编程式便捷入口使用。
     */
    public static LockOptions defaults() {
        return withUser(false);
    }

    /**
     * 从注解实例读取参数（切面使用）。
     */
    public static LockOptions from(RedisLock lock) {
        return LockOptions.builder()
                .waitTime(lock.waitTime())
                .leaseTime(lock.leaseTime())
                .timeUnit(lock.timeUnit())
                .lockType(lock.lockType())
                .perUser(lock.perUser())
                .failMessage(lock.failMessage())
                .build();
    }

    /**
     * 从参数实例读取参数（编程式使用）。
     */
    public static LockOptions withUser(boolean perUser) {
        return LockOptions.builder()
                .waitTime(RedisLock.DEFAULT_WAIT_TIME)
                .leaseTime(RedisLock.DEFAULT_LEASE_TIME)
                .timeUnit(TimeUnit.SECONDS)
                .lockType(RedisLockType.RE_ENTRANT_LOCK)
                .perUser(perUser)
                .failMessage(RedisLock.DEFAULT_FAIL_MESSAGE)
                .build();
    }
}
