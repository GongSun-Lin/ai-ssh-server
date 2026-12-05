package cn.csl.types.utils;

import cn.csl.types.config.JwtProperties;
import cn.csl.types.enums.common.ResponseCode;
import cn.csl.types.exception.ThrowUtils;
import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Date;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * JWT 工具类
 *
 * <p>密钥、有效期、时钟偏差均来自 {@link JwtProperties}（application.yml 中的 {@code jwt} 前缀）
 *
 * <p>使用示例：</p>
 * <pre>{@code
 * String token = jwtUtils.generateJwt(Map.of(JwtUtils.CLAIM_USER_ID, userId, "username", account));
 * Optional<Claims> claims = jwtUtils.parseQuietly(token);
 * }</pre>
 *
 * <p>注意：JWT 的 payload 只是 Base64URL 编码，并没有加密，
 * 因此不要在其中存放密码、手机号等敏感信息。</p>
 */
@Component
public class JwtUtils {

    /**
     * 用户 ID 在 payload 中的键名
     */
    public static final String CLAIM_USER_ID = "userId";

    /**
     * HS256 要求密钥长度不少于 256 位（32 字节）
     */
    private static final int MIN_KEY_BYTES = 32;

    private final JwtProperties jwtProperties;

    private final SecretKey secretKey;

    /**
     * JwtParser 是线程安全的，构造一次即可复用
     */
    private final JwtParser parser;

    public JwtUtils(JwtProperties jwtProperties) {
        String secret = jwtProperties.getSecret();
        if (StringUtils.isBlank(secret)) {
            throw new IllegalStateException("jwt.secret 未配置");
        }
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < MIN_KEY_BYTES) {
            throw new IllegalStateException("jwt.secret 至少需要 " + MIN_KEY_BYTES
                    + " 字节（当前 " + keyBytes.length + " 字节），HS256 要求密钥不短于 256 位");
        }
        Duration clockSkew = jwtProperties.getClockSkew();
        long clockSkewSeconds = clockSkew == null ? 0 : Math.max(0, clockSkew.toSeconds());

        this.jwtProperties = jwtProperties;
        this.secretKey = Keys.hmacShaKeyFor(keyBytes);
        this.parser = Jwts.parser()
                .verifyWith(secretKey)
                .clockSkewSeconds(clockSkewSeconds)
                .build();
    }

    // region 生成

    /**
     * 生成 JWT 令牌（使用默认有效期）
     *
     * @param claims JWT 第二部分负载 payload 中存储的内容
     * @return JWT 令牌
     */
    public String generateJwt(Map<String, Object> claims) {
        return generateJwt(null, claims, jwtProperties.getExpire());
    }

    /**
     * 生成 JWT 令牌（使用默认有效期，并设置 subject）
     *
     * @param subject 主题，通常存放用户 ID
     * @param claims  JWT 第二部分负载 payload 中存储的内容
     * @return JWT 令牌
     */
    public String generateJwt(String subject, Map<String, Object> claims) {
        return generateJwt(subject, claims, jwtProperties.getExpire());
    }

    /**
     * 生成 JWT 令牌（自定义有效期）
     *
     * @param claims JWT 第二部分负载 payload 中存储的内容
     * @param ttl    有效期
     * @return JWT 令牌
     */
    public String generateJwt(Map<String, Object> claims, Duration ttl) {
        return generateJwt(null, claims, ttl);
    }

    /**
     * 生成 JWT 令牌（自定义有效期，毫秒）
     *
     * @param claims    JWT 第二部分负载 payload 中存储的内容
     * @param ttlMillis 有效期，单位毫秒
     * @return JWT 令牌
     */
    public String generateJwt(Map<String, Object> claims, long ttlMillis) {
        return generateJwt(null, claims, Duration.ofMillis(ttlMillis));
    }

    /**
     * 生成 JWT 令牌（自定义 subject 与有效期）
     *
     * <p>令牌会自动带上 jti（唯一 ID，可用于注销黑名单）与 iat（签发时间）。</p>
     *
     * @param subject 主题，为空时不设置
     * @param claims  JWT 第二部分负载 payload 中存储的内容
     * @param ttl     有效期，必须大于 0
     * @return JWT 令牌
     */
    public String generateJwt(String subject, Map<String, Object> claims, Duration ttl) {
        ThrowUtils.throwIf(claims == null, ResponseCode.PARAMS_ERROR, "JWT 负载不能为空");
        ThrowUtils.throwIf(ttl == null || ttl.isZero() || ttl.isNegative(),
                ResponseCode.PARAMS_ERROR, "JWT 有效期必须大于 0");

        Date now = new Date();
        JwtBuilder builder = Jwts.builder()
                .id(UUID.randomUUID().toString())
                .issuedAt(now)
                .claims(claims)
                .expiration(new Date(now.getTime() + ttl.toMillis()))
                .signWith(secretKey, Jwts.SIG.HS256);
        if (StringUtils.isNotBlank(subject)) {
            builder.subject(subject);
        }
        return builder.compact();
    }

    // endregion

    // region 解析

    /**
     * 解析 JWT 令牌
     *
     * <p>令牌过期、签名不合法或格式错误时会抛出 JJWT 的运行时异常
     * （{@link JwtException} 及其子类），业务层若不需要感知异常请使用 {@link #parseQuietly(String)}。</p>
     *
     * @param jwt JWT 令牌
     * @return JWT 第二部分负载 payload 中存储的内容
     * @throws JwtException                           令牌非法或已过期
     * @throws cn.csl.types.exception.BusinessException 令牌为空
     */
    public Claims parseJWT(String jwt) {
        ThrowUtils.throwIf(StringUtils.isBlank(jwt), ResponseCode.PARAMS_ERROR, "JWT 令牌不能为空");
        return parser.parseSignedClaims(jwt).getPayload();
    }

    /**
     * 静默解析 JWT 令牌，不抛异常
     *
     * @param jwt JWT 令牌
     * @return 解析成功返回 payload，令牌为空/非法/过期时返回 {@link Optional#empty()}
     */
    public Optional<Claims> parseQuietly(String jwt) {
        if (StringUtils.isBlank(jwt)) {
            return Optional.empty();
        }
        try {
            return Optional.of(parseJWT(jwt));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /**
     * 校验 JWT 令牌是否有效（签名正确且未过期）
     *
     * @param jwt JWT 令牌
     * @return 是否有效
     */
    public boolean isValid(String jwt) {
        return parseQuietly(jwt).isPresent();
    }

    // endregion

    // region 读取 Claims

    /**
     * 获取 subject
     *
     * @param jwt JWT 令牌
     * @return subject，不存在或令牌非法时返回 {@link Optional#empty()}
     */
    public Optional<String> getSubject(String jwt) {
        return parseQuietly(jwt).map(Claims::getSubject);
    }

    /**
     * 获取指定 claim
     *
     * @param jwt          JWT 令牌
     * @param name         claim 名称
     * @param requiredType claim 类型
     * @param <T>          claim 类型
     * @return claim 值，不存在或类型不匹配时返回 {@link Optional#empty()}
     */
    public <T> Optional<T> getClaim(String jwt, String name, Class<T> requiredType) {
        ThrowUtils.throwIf(StringUtils.isBlank(name), ResponseCode.PARAMS_ERROR, "claim 名称不能为空");
        return parseQuietly(jwt).flatMap(claims -> {
            try {
                return Optional.ofNullable(claims.get(name, requiredType));
            } catch (JwtException | IllegalArgumentException e) {
                return Optional.empty();
            }
        });
    }

    /**
     * 获取用户 ID
     *
     * <p>兼容 claim 中存放 Integer、Long、字符串数字三种情况。</p>
     *
     * @param jwt JWT 令牌
     * @return 用户 ID，不存在或令牌非法时返回 {@link Optional#empty()}
     */
    public Optional<Long> getUserId(String jwt) {
        return parseQuietly(jwt).flatMap(claims -> {
            Object value = claims.get(CLAIM_USER_ID);
            if (value instanceof Number number) {
                return Optional.of(number.longValue());
            }
            if (value instanceof String text && StringUtils.isNumeric(text)) {
                return Optional.of(Long.parseLong(text));
            }
            return Optional.empty();
        });
    }

    /**
     * 获取过期时间
     *
     * @param jwt JWT 令牌
     * @return 过期时间，不存在或令牌非法时返回 {@link Optional#empty()}
     */
    public Optional<Date> getExpiration(String jwt) {
        return parseQuietly(jwt).map(Claims::getExpiration);
    }

    /**
     * 获取剩余有效期
     *
     * <p>在时钟偏差范围内被放行的令牌可能返回负数，调用方按需处理。</p>
     *
     * @param jwt JWT 令牌
     * @return 剩余毫秒数，不存在或令牌非法时返回 {@link Optional#empty()}
     */
    public Optional<Long> getRemainingMillis(String jwt) {
        return getExpiration(jwt).map(expiration -> expiration.getTime() - System.currentTimeMillis());
    }

    // endregion
}
