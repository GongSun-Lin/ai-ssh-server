package cn.csl.trigger.http.component;

import cn.csl.api.dto.response.common.EnumVO;
import cn.csl.api.dto.response.common.EnumValueVO;
import cn.csl.types.common.BaseEnum;
import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AssignableTypeFilter;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 *  枚举目录
 */
@Slf4j
@Component
public class EnumCatalog {

    /**
     * 枚举所在包
     */
    @Value("${enums.package}")
    private String enumPackage;

    /**
     * 枚举缓存：运行时枚举固定不变，注入完成后初始化一次
     */
    @Getter
    private List<EnumVO> enumCache;

    @PostConstruct
    public void init() {
        enumCache = initEnumCache(enumPackage);
    }

    /**
     * 扫描枚举包，提取所有实现了 BaseEnum 的枚举并构建缓存
     */
    private static List<EnumVO> initEnumCache(String enumPackage) {
        // 通过 BaseEnum 接口过滤，只扫描实现了 BaseEnum 的类（即所有业务枚举）
        ClassPathScanningCandidateComponentProvider scanner =
                new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AssignableTypeFilter(BaseEnum.class));
        List<EnumVO> enumVOList = new ArrayList<>();
        Set<BeanDefinition> candidates = scanner.findCandidateComponents(enumPackage);
        for (BeanDefinition beanDefinition : candidates) {
            String className = beanDefinition.getBeanClassName();
            try {
                Class<?> clazz = Class.forName(className);
                // 防御性校验：只处理枚举且实现了 BaseEnum（过滤结果理论上已保证）
                if (!clazz.isEnum() || !BaseEnum.class.isAssignableFrom(clazz)) {
                    continue;
                }
                EnumVO enumVO = new EnumVO();
                enumVO.setEnumName(clazz.getSimpleName())
                        .setEnumValueList(buildEnumValueList(clazz));
                enumVOList.add(enumVO);
            } catch (ClassNotFoundException e) {
                log.warn("枚举类加载失败，class: {}", className, e);
            }
        }
        return enumVOList;
    }

    /**
     * 提取单个枚举类的所有枚举项
     *
     * @param enumClass 枚举类
     * @return 枚举项列表
     */
    private static List<EnumValueVO> buildEnumValueList(Class<?> enumClass) {
        List<EnumValueVO> enumValueList = new ArrayList<>();
        for (Object enumConstant : enumClass.getEnumConstants()) {
            // BaseEnum 提供统一的 getText / getValue，无需按具体枚举写反射
            BaseEnum<?> baseEnum = (BaseEnum<?>) enumConstant;
            EnumValueVO enumValueVO = new EnumValueVO();
            enumValueVO.setName(((Enum<?>) enumConstant).name())
                    .setText(baseEnum.getText())
                    .setValue(baseEnum.getValue());
            enumValueList.add(enumValueVO);
        }
        return enumValueList;
    }
}
