package cn.csl.domain.agent.service.agent;

import cn.csl.domain.agent.model.valobj.AiAgentConfigTableVO;
import cn.csl.domain.agent.model.valobj.properties.AiAgentAutoConfigProperties;
import cn.csl.domain.agent.service.IAgentService;
import lombok.RequiredArgsConstructor;
import org.apache.commons.collections4.MapUtils;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * @Author 陈世流
 * @Date 2026/11/30 14:00
 * @Description: 智能体服务实现类
 */
@Service
@RequiredArgsConstructor
public class AgentServiceImpl implements IAgentService {
    private final AiAgentAutoConfigProperties aiAgentAutoConfigProperties;

    /**
     * 查询AI智能配置列表
     *
     * @return
     */
    @Override
    public List<AiAgentConfigTableVO.Agent> queryAiAgentConfigList() {
        // 获取所有表配置
        Map<String, AiAgentConfigTableVO> tables = aiAgentAutoConfigProperties.getTables();
        // 检查表配置是否为空
        if (MapUtils.isEmpty(tables)) {
            return List.of();
        }

        // 遍历所有表配置，提取智能智能体配置
        List<AiAgentConfigTableVO.Agent> agentList = new ArrayList<>();
        for (AiAgentConfigTableVO tableVO : tables.values()) {
            if (null != tableVO) {
                agentList.add(tableVO.getAgent());
            }
        }
        return agentList;
    }
}
