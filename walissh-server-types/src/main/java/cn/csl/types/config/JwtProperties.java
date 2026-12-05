package cn.csl.types.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * JWT 配置
 *
 * <p>对应 application.yml 中的 {@code jwt} 前缀配置。密钥不要写死在代码里，
 * 生产环境应通过环境变量 {@code JWT_SECRET} 覆盖。</p>
 */
@Data
@Component
@ConfigurationProperties(prefix = "jwt")
public class JwtProperties {

    /**
     * 签名密钥，HS256 要求至少 32 字节（256 位）
     */
    private String secret;

    /**
     * 令牌默认有效期
     */
    private Duration expire = Duration.ofHours(12);

    /**
     * 解析时允许的时钟偏差。
     * <p>多节点部署时机器时间可能存在秒级差异，留出一定偏差可避免刚签发的令牌被误判为过期。</p>
     */
    private Duration clockSkew = Duration.ofSeconds(60);
}
