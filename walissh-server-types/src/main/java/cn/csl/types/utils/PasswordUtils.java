package cn.csl.types.utils;

import cn.csl.types.enums.common.ResponseCode;
import cn.csl.types.exception.ThrowUtils;
import lombok.experimental.UtilityClass;
import org.apache.commons.lang3.StringUtils;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * 密码加密工具类
 * <p>
 * 使用 BCrypt 单向哈希：盐值由 BCrypt 随机生成并内嵌在哈希串中（形如 $2a$10$...，固定 60 位），
 * 所以不需要在用户表单独存盐值字段，也不需要全局盐值，且同一个密码每次加密结果都不同。
 * <p>
 *
 */
@UtilityClass
public class PasswordUtils {

    /**
     * BCrypt 强度，迭代次数为 2^strength
     */
    private static final int BCRYPT_STRENGTH = 10;

    private static final BCryptPasswordEncoder PASSWORD_ENCODER = new BCryptPasswordEncoder(BCRYPT_STRENGTH);

    /**
     * 空转用的密文，用于用户不存在时抹平校验耗时（见 {@link #fakeMatches}）
     */
    public static final String DUMMY_HASH = PASSWORD_ENCODER.encode("dummy_password");

    /**
     * 加密密码
     *
     * @param rawPassword 明文密码
     * @return BCrypt 哈希串
     */
    public static String encode(String rawPassword) {
        ThrowUtils.throwIf(StringUtils.isBlank(rawPassword), ResponseCode.PARAMS_ERROR, "密码为空");
        return PASSWORD_ENCODER.encode(rawPassword);
    }

    /**
     * 校验明文密码与数据库中存储的密文是否匹配
     *
     * @param rawPassword     明文密码
     * @param encryptPassword 数据库中存储的密文
     * @return 是否匹配
     */
    public static boolean matches(String rawPassword, String encryptPassword) {
        if (StringUtils.isAnyBlank(rawPassword, encryptPassword)) {
            return false;
        }
        return PASSWORD_ENCODER.matches(rawPassword, encryptPassword);
    }

    /**
     * 用户不存在时调用，空转一次等价的哈希校验
     * 避免攻击者通过响应耗时差异判断账号是否注册，造成账号枚举
     *
     * @param rawPassword 明文密码
     */
    public static void fakeMatches(String rawPassword) {
        PASSWORD_ENCODER.matches(rawPassword, DUMMY_HASH);
    }
}
