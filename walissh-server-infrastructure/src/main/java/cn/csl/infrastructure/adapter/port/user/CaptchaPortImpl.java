package cn.csl.infrastructure.adapter.port.user;

import cn.hutool.captcha.CaptchaUtil;
import cn.hutool.captcha.CircleCaptcha;
import cn.csl.domain.user.adapter.port.CaptchaPort;
import cn.csl.domain.user.model.valobj.CaptchaResult;
import cn.csl.types.constant.RedisConstant;
import cn.csl.types.enums.common.ResponseCode;
import cn.csl.types.exception.ThrowUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.util.concurrent.TimeUnit;

/**
 * 图形验证码端口实现：Hutool 生成图片，Redis 存储校验码。
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class CaptchaPortImpl implements CaptchaPort {

    /**
     * 验证码过期时间（秒）
     */
    private static final long CAPTCHA_EXPIRE_SECONDS = 30;

    private final StringRedisTemplate stringRedisTemplate;

    /**
     * 生成验证码并写入存储，返回图片内容
     * @param sessionId 会话 id，用于关联验证码
     * @return
     */
    @Override
    public CaptchaResult generate(String sessionId) {
        ThrowUtils.throwIf(StringUtils.isBlank(sessionId), ResponseCode.PARAMS_ERROR, "会话 id 为空！");

        //创建验证码
        CircleCaptcha captcha = CaptchaUtil.createCircleCaptcha(200, 100, 4, 20);
        //验证码
        String code = captcha.getCode();
        log.info("sessionId: {}, captcha: {}", sessionId, code);

        String redisKey = RedisConstant.CAPTCHA_KEY_PREFIX + sessionId;
        stringRedisTemplate.opsForValue().set(redisKey, code, CAPTCHA_EXPIRE_SECONDS, TimeUnit.SECONDS);

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        captcha.write(outputStream);
        return new CaptchaResult(outputStream.toByteArray(), MediaType.IMAGE_PNG_VALUE);
    }

    /**
     * 校验验证码，校验通过后立即失效
     * @param sessionId 会话 id
     * @param input     用户输入
     */
    @Override
    public void verify(String sessionId, String input) {
        ThrowUtils.throwIf(StringUtils.isAnyBlank(sessionId, input), ResponseCode.PARAMS_ERROR, "验证码为空！");

        String redisKey = RedisConstant.CAPTCHA_KEY_PREFIX + sessionId;
        String redisCaptcha = stringRedisTemplate.opsForValue().get(redisKey);
        ThrowUtils.throwIf(StringUtils.isBlank(redisCaptcha), ResponseCode.PARAMS_ERROR, "验证码不存在或已过期！");
        ThrowUtils.throwIf(!redisCaptcha.equalsIgnoreCase(input), ResponseCode.PARAMS_ERROR, "验证码错误！");

        stringRedisTemplate.delete(redisKey);
    }
}
