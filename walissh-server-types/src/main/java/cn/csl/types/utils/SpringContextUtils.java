package cn.csl.types.utils;

import jakarta.validation.constraints.NotNull;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.support.BeanDefinitionBuilder;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.core.env.Environment;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;

/**
 * Spring 上下文获取工具
 *
 */
@Component
@Slf4j
public class SpringContextUtils implements ApplicationContextAware {

    private static ApplicationContext applicationContext;

    @Override
    public void setApplicationContext(@NotNull ApplicationContext applicationContext) throws BeansException {
        SpringContextUtils.applicationContext = applicationContext;
    }

    /**
     * 通用的Bean注册方法（覆盖注册：已存在则先清理单例与定义）
     */
    public static synchronized <T> void registerBean(String beanName, Class<T> beanClass, T beanInstance) {
        if (StringUtils.isBlank(beanName)) {
            throw new IllegalArgumentException("beanName 不能为空");
        }
        if (beanClass == null || beanInstance == null) {
            throw new IllegalArgumentException("beanClass / beanInstance 不能为空: " + beanName);
        }
        if (!(applicationContext.getAutowireCapableBeanFactory() instanceof DefaultListableBeanFactory beanFactory)) {
            throw new IllegalStateException("当前 ApplicationContext 不支持动态注册 Bean: " + applicationContext.getClass());
        }

        // 1. 先销毁旧单例，避免 getBean 命中缓存中的旧实例（不依赖 Spring 版本内部行为）
        if (beanFactory.containsSingleton(beanName)) {
            beanFactory.destroySingleton(beanName);
        }
        // 2. 再移除旧定义，避免 BeanDefinitionOverrideException（Boot 默认禁止覆盖）
        if (beanFactory.containsBeanDefinition(beanName)) {
            beanFactory.removeBeanDefinition(beanName);
        }
        // 3. 类型检查
        if (!beanClass.isInstance(beanInstance)) {
            throw new IllegalArgumentException("beanInstance 类型与 beanClass 不匹配: " + beanName
                    + ", expected=" + beanClass.getName() + ", actual=" + beanInstance.getClass().getName());
        }

        // 4. 注册新定义
        BeanDefinition beanDefinition = BeanDefinitionBuilder
                .genericBeanDefinition(beanClass, () -> beanInstance)
                .getRawBeanDefinition();
        try {
            // 5. 注册新定义
            beanFactory.registerBeanDefinition(beanName, beanDefinition);
        } catch (RuntimeException e) {
            log.error("注册Bean失败: {}, type={}", beanName, beanClass.getName(), e);
            throw e;
        }

        log.info("成功注册Bean: {}, type={}", beanName, beanClass.getName());
    }

    /**
     * 通过名称获取 Bean
     *
     * @param beanName
     * @return
     */
    public static Object getBean(String beanName) {
        if (StringUtils.isBlank(beanName)) {
            return null;
        }
        return applicationContext.getBean(beanName);
    }

    /**
     * 通过 class 获取 Bean
     *
     * @param beanClass
     * @param <T>
     * @return
     */
    public static <T> T getBean(Class<T> beanClass) {
        if (beanClass == null) {
            return null;
        }
        return applicationContext.getBean(beanClass);
    }

    /**
     * 通过名称和类型获取 Bean
     *
     * @param beanName
     * @param beanClass
     * @param <T>
     * @return
     */
    public static <T> T getBean(String beanName, Class<T> beanClass) {
        if (StringUtils.isBlank(beanName) || beanClass == null) {
            return null;
        }
        return applicationContext.getBean(beanName, beanClass);
    }

    /**
     * 获取 Environment
     *
     * @return Spring Environment
     */
    public static Environment getEnvironment() {
        return applicationContext.getEnvironment();
    }

    /**
     * 直接读取配置项
     *
     * @param key 配置 key
     * @return 配置值
     */
    public static String getProperty(String key) {
        if (StringUtils.isBlank(key)) {
            return null;
        }
        return applicationContext.getEnvironment().getProperty(key);
    }
}