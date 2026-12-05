package cn.csl.domain.agent.service;

import cn.csl.domain.agent.model.valobj.AiAgentConfigTableVO;

import java.util.List;

/**
 * @Author 陈世流
 * @Date 2026/11/30 14:00
 * @Description: 智能体服务
 */
public interface IAgentService {
    /**
     * 查询AI智能配置列表
     *
     * @return
     */
    List<AiAgentConfigTableVO.Agent> queryAiAgentConfigList();
}
