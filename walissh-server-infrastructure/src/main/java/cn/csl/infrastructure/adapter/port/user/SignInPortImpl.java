package cn.csl.infrastructure.adapter.port.user;

import cn.csl.domain.user.adapter.port.SignInPort;
import cn.csl.types.constant.RedisConstant;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.ArrayUtils;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.Year;
import java.util.ArrayList;
import java.util.List;

/**
 * 用户签到端口实现：基于 Redis BitMap。
 */
@Component
@RequiredArgsConstructor
public class SignInPortImpl implements SignInPort {

    private final StringRedisTemplate stringRedisTemplate;

    /**
     * 用户签到
     * @param userId 用户 id
     * @return
     */
    @Override
    public boolean signIn(long userId) {
        LocalDate now = LocalDate.now();
        int year = now.getYear();
        String redisKey = RedisConstant.getUserSignInRedisKey(year, userId);

        // 判断 key 是否已存在（首次签到时为 false）
        boolean keyExists = stringRedisTemplate.hasKey(redisKey);
        // 获取当天日期是一年中的第几天，作为偏移量（从 1 开始计数）
        long offset = now.getDayOfYear();

        Boolean signed = stringRedisTemplate.opsForValue().getBit(redisKey, offset);
        if (!Boolean.TRUE.equals(signed)) {
            stringRedisTemplate.opsForValue().setBit(redisKey, offset, true);
            // 首次创建时设置过期时间为当年总天数 + 1，避免每次签到都刷新过期时间
            if (!keyExists) {
                int totalDays = Year.of(year).length();
                stringRedisTemplate.expire(redisKey, Duration.ofDays(totalDays + 1L));
            }
        }
        return true;
    }

    /**
     * 获取用户签到记录
     *
     * @param userId 用户 id
     * @param year   年份，为空时取当前年份
     * @return
     */
    @Override
    public List<Integer> records(long userId, Integer year) {
        int targetYear = year == null ? LocalDate.now().getYear() : year;
        String redisKey = RedisConstant.getUserSignInRedisKey(targetYear, userId);
        int totalDays = Year.of(targetYear).length();

        // 一次 GET 取出整个 BitMap，避免按天循环 GETBIT（最多 365 次网络往返）
        byte[] bitmap = stringRedisTemplate.execute((RedisCallback<byte[]>) connection ->
                connection.stringCommands().get(redisKey.getBytes(StandardCharsets.UTF_8)));

        List<Integer> result = new ArrayList<>();
        if (ArrayUtils.isEmpty(bitmap)) {
            return result;
        }
        for (int day = 1; day <= totalDays; day++) {
            if (isBitSet(bitmap, day)) {
                result.add(day);
            }
        }
        return result;
    }

    /**
     * 读取 BitMap 中指定偏移位的值。
     * <p>Redis SETBIT 的 offset 0 对应第一个字节的最高位。</p>
     */
    private static boolean isBitSet(byte[] bitmap, int offset) {
        int byteIndex = offset >> 3;
        if (byteIndex >= bitmap.length) {
            return false;
        }
        int bitIndex = 7 - (offset & 7);
        return (bitmap[byteIndex] & (1 << bitIndex)) != 0;
    }
}
