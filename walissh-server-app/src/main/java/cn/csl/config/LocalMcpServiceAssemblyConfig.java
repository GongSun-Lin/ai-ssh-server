package cn.csl.config;

import cn.csl.domain.agent.service.armory.matter.mcp.server.MyTestMcpService;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * @Author 陈世流
 * @Date 2026/11/28 17:12
 * @Description: 本地MCP服务装配类
 */
@Configuration
public class LocalMcpServiceAssemblyConfig {

    /**
     * @param myTestMcpService
     * @return org.springframework.ai.patch.ToolCallbackProvider
     * @Description: Bean 名称要和配置文件对上，否则装配时找不到对应的 Bean
     * @Author: 陈世流
     * @Date: 2026/11/28 17:15
     */
    @Bean("myToolCallbackTest")
    public ToolCallbackProvider toolCallbackProvider(MyTestMcpService myTestMcpService) {
        return MethodToolCallbackProvider.builder().toolObjects(myTestMcpService).build();
    }
}
