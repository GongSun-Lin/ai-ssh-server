package cn.csl.domain.agent.service.armory.matter.mcp.client.impl;

import cn.csl.domain.agent.model.valobj.AiAgentConfigTableVO;
import cn.csl.domain.agent.service.armory.matter.mcp.client.IToolMcpCreateService;
import cn.csl.types.exception.AgentException;
import cn.csl.types.utils.SpringContextUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.stereotype.Service;

/**
 * @Description: 本地工具 MCP 创建服务实现类
 * @Author: 陈世流
 * @Date: 2026/11/28 16:56
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class LocalIToolMcpCreateServiceImpl implements IToolMcpCreateService {
    /**
     * 构建工具回调
     *
     * @param toolMcp
     * @return
     * @throws Exception
     */
    @Override
    public ToolCallback[] buildToolCallback(AiAgentConfigTableVO.Module.ChatModel.ToolMcp toolMcp) throws AgentException {
        AiAgentConfigTableVO.Module.ChatModel.ToolMcp.LocalServerParameters localConfig = toolMcp.getLocal();

        String name = localConfig.getName();

        ToolCallbackProvider localToolCallbackProvider = (ToolCallbackProvider) SpringContextUtils.getBean(name);
        if (localToolCallbackProvider == null) {
            throw new AgentException("不存在这个工具回调！");
        }
        log.info("patch local mcp initialize {}", name);

        return localToolCallbackProvider.getToolCallbacks();
    }
}