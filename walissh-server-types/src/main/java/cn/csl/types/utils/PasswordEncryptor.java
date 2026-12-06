package cn.csl.types.utils;

import cn.hutool.core.util.RandomUtil;
import cn.hutool.crypto.Mode;
import cn.hutool.crypto.Padding;
import cn.hutool.crypto.digest.DigestUtil;
import cn.hutool.crypto.symmetric.AES;
import lombok.experimental.UtilityClass;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * 凭据加解密工具类（AES/CBC 可逆加密）。
 * <p>
 * 与 {@link PasswordUtils} 的 BCrypt 单向哈希不同，SSH 登录需要还原明文密码 / 私钥，
 * 因此这里使用可逆的 AES 加密。密文格式为 {@code ENC:Base64(IV):Base64(密文)}，
 * 前缀用于区分明文与密文，避免重复加密或误解密。
 */
@Slf4j
@UtilityClass
public class PasswordEncryptor {

    /**
     * 密文前缀
     */
    public static final String CIPHER_PREFIX = "ENC:";

    /**
     * 配置项：AES 密钥
     */
    private static final String SECRET_KEY_PROPERTY = "ssh.credential.secret-key";

    /**
     * 默认密钥，生产环境务必通过 ssh.credential.secret-key / SSH_CREDENTIAL_SECRET 覆盖
     */
    private static final String DEFAULT_SECRET_KEY = "walissh-dev-ssh-credential-key12";

    /**
     * IV 与密文的分隔符
     */
    private static final String SEPARATOR = ":";

    /**
     * CBC 模式 IV 长度（字节）
     */
    private static final int IV_LENGTH = 16;

    private static volatile byte[] aesKey;

    /**
     * 判断字符串是否已是密文
     *
     * @param value 待判断字符串
     * @return 是否密文
     */
    public static boolean isEncrypted(String value) {
        return StringUtils.startsWith(value, CIPHER_PREFIX);
    }

    /**
     * 加密，空串 / 已加密的字符串原样返回
     *
     * @param plainText 明文
     * @return 密文
     */
    public static String encrypt(String plainText) {
        if (StringUtils.isBlank(plainText) || isEncrypted(plainText)) {
            return plainText;
        }
        byte[] iv = RandomUtil.randomBytes(IV_LENGTH);
        AES aes = new AES(Mode.CBC, Padding.PKCS5Padding, resolveKey(), iv);
        String cipherText = aes.encryptBase64(plainText);
        return CIPHER_PREFIX + Base64.getEncoder().encodeToString(iv) + SEPARATOR + cipherText;
    }

    /**
     * 解密，明文 / 空串原样返回
     *
     * @param cipherText 密文
     * @return 明文
     */
    public static String decrypt(String cipherText) {
        if (!isEncrypted(cipherText)) {
            return cipherText;
        }
        String body = cipherText.substring(CIPHER_PREFIX.length());
        String[] parts = body.split(SEPARATOR, 2);
        if (parts.length != 2) {
            throw new IllegalArgumentException("非法的密文格式");
        }
        byte[] iv = Base64.getDecoder().decode(parts[0]);
        AES aes = new AES(Mode.CBC, Padding.PKCS5Padding, resolveKey(), iv);
        return aes.decryptStr(parts[1]);
    }

    /**
     * 获取 AES 密钥（SHA-256 派生为固定 32 字节）
     */
    private static byte[] resolveKey() {
        if (aesKey == null) {
            synchronized (PasswordEncryptor.class) {
                if (aesKey == null) {
                    aesKey = DigestUtil.sha256(resolveSecretKey().getBytes(StandardCharsets.UTF_8));
                }
            }
        }
        return aesKey;
    }

    /**
     * 读取配置的密钥，读取不到时回退到默认值
     */
    private static String resolveSecretKey() {
        try {
            String secretKey = SpringContextUtils.getProperty(SECRET_KEY_PROPERTY);
            if (StringUtils.isNotBlank(secretKey)) {
                return secretKey;
            }
        } catch (Exception e) {
            log.debug("读取 SSH 凭据密钥配置失败，使用默认密钥", e);
        }
        return DEFAULT_SECRET_KEY;
    }
}
