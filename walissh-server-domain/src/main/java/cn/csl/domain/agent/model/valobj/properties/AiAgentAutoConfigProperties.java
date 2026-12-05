package cn.csl.domain.agent.model.valobj.properties;

import cn.csl.domain.agent.model.valobj.AiAgentConfigTableVO;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Map;

/**
 * @Author 陈世流
 * @Date 2026/11/26 09:47
 * @Description: AI代理自动配置属性 从配置文件读取
 */
@Data
@ConfigurationProperties(prefix = "ai.agent.config", ignoreInvalidFields = true)
public class AiAgentAutoConfigProperties {

    /**
     * 是否启用自动配置
     */
    private boolean enable = false;
    /**
     * 配置的表信息
     */
    private Map<String, AiAgentConfigTableVO> tables;
}
