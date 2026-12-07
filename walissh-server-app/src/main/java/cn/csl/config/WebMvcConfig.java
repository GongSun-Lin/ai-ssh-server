package cn.csl.config;


import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.csl.trigger.http.interceptor.ContextCleanupInterceptor;
import cn.csl.types.common.StringToBaseEnumConverterFactory;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;
import org.springframework.format.FormatterRegistry;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * @description spring mvc配置类
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
public class WebMvcConfig implements WebMvcConfigurer {

    /**
     * Sa-Token 拦截器放行的公开路径。
     * <p>
     * 这里只放行「无需登录」的接口与静态资源；需要管理员角色的 /user/** 接口
     * 统一在 {@code SaTokenInterceptor} 中通过 SaRouter 做路由级角色校验。
     */
    private static final String[] SA_TOKEN_EXCLUDE_PATHS = {
            "/error",
            // 登录 / 注册 / 验证码 / 当前登录用户
            "/user/login/**",
            "/user/register/**",
            "/user/get/login/**",
            "/user/get/captcha/**",
            "/v1/ssh/**", // TODO 测试期间放行
            "/v1/agent/**", // TODO  测试期间放行
            "/common/**", // 枚举字典等公共接口
            // knife4j / swagger 文档资源
            "/doc.html", "/webjars/**", "/v3/api-docs/**",
            "/swagger-resources/**", "/swagger-ui/**", "/favicon.ico",
            // 前端静态资源
            "/static/**", "/css/**", "/js/**", "/img/**", "/images/**"
    };

    private final ContextCleanupInterceptor contextCleanupInterceptor;
    private final SaInterceptor saInterceptor;

    /**
     * 注册自定义拦截器
     *
     * @param registry 注册器
     */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 上下文清理拦截器 —— 第一个注册，确保 afterCompletion 最后一个执行，
        // 在所有业务拦截器完成后统一清理 ThreadLocal
        registry.addInterceptor(contextCleanupInterceptor)
                .addPathPatterns("/**");
        // 注册 Sa-Token 拦截器：登录校验 + 管理员接口路由级角色校验
        // （注解式鉴权由 SaInterceptor 自动开启）
        registry.addInterceptor(saInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns(SA_TOKEN_EXCLUDE_PATHS);
    }

    /**
     * 注册自定义类型转换器
     *
     * @param registry 转换器注册器
     */
    @Override
    public void addFormatters(FormatterRegistry registry) {
        // 表单 / query 参数绑定 BaseEnum 时支持按 value / text / name 三种形式转换，
        // 与 JSON 入参（BaseEnumDeserializer）行为对齐
        registry.addConverterFactory(new StringToBaseEnumConverterFactory());
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                // 放行哪些域名（必须用 patterns，否则 * 会和 allowCredentials 冲突）
                .allowedOriginPatterns("*")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .exposedHeaders("*")
                // 允许发送 Cookie
                .allowCredentials(true);
    }
}
