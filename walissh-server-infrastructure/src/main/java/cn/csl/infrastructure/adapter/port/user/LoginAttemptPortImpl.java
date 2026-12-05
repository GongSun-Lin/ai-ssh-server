package cn.csl.infrastructure.adapter.port.user;

import cn.csl.domain.user.adapter.port.LoginAttemptPort;
import cn.csl.types.constant.RedisConstant;
import cn.csl.types.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

/**
 * 登录失败计数与账号锁定端口实现：基于 Redis 计数器。
 */
@Component
@RequiredArgsConstructor
public class LoginAttemptPortImpl implements LoginAttemptPort {

    /**
     * 失败计数窗口（分钟）
     */
    private static final long FAIL_WINDOW_MINUTES = 30;

    /**
     * 锁定时间（分钟）
     */
    private static final long LOCK_MINUTES = 30;

    private final StringRedisTemplate stringRedisTemplate;

    /**
     * 检查账号是否被锁定
     * @param account 账号
     */
    @Override
    public void checkLocked(String account) {
        String lockKey = RedisConstant.REDIS_KEY_LOGIN_LOCK + account;
        if (stringRedisTemplate.hasKey(lockKey)) {
            Long remaining = stringRedisTemplate.getExpire(lockKey, TimeUnit.MINUTES);
            long minutes = remaining < 0 ? 0 : remaining;
            throw new BusinessException("登录失败次数过多，账号已临时锁定，请 " + minutes + " 分钟后重试");
        }
    }

    /**
     * 记录登录失败次数
     * @param account 账号
     */
    @Override
    public void recordFailure(String account) {
        // 增加失败次数
        String failKey = RedisConstant.REDIS_KEY_LOGIN_FAIL_COUNT + account;
        Long count = stringRedisTemplate.opsForValue().increment(failKey);
        if (count != null && count == 1L) {
            // 设置失败次数过期时间
            stringRedisTemplate.expire(failKey, FAIL_WINDOW_MINUTES, TimeUnit.MINUTES);
        }

        // 检查是否超过最大失败次数
        if (count != null && count >= RedisConstant.MAX_LOGIN_FAIL_COUNT) {
            String lockKey = RedisConstant.REDIS_KEY_LOGIN_LOCK + account;
            // 设置账号锁定过期时间
            stringRedisTemplate.opsForValue().set(lockKey, "1", LOCK_MINUTES, TimeUnit.MINUTES);
            // 删除失败计数，避免重复锁定
            stringRedisTemplate.delete(failKey);
        }
    }

    /**
     * 清空登录失败次数与账号锁定状态
     * @param account 账号
     */
    @Override
    public void clear(String account) {
        stringRedisTemplate.delete(RedisConstant.REDIS_KEY_LOGIN_FAIL_COUNT + account);
        stringRedisTemplate.delete(RedisConstant.REDIS_KEY_LOGIN_LOCK + account);
    }
}
