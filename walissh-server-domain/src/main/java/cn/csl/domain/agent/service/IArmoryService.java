package cn.csl.domain.agent.service;

import cn.csl.domain.agent.model.valobj.AiAgentConfigTableVO;

import java.util.List;

/**
 * 装配接口
 */
public interface IArmoryService {
    /**
     * 装配配置文件里面的智能体
     *
     * @param tables 装配表
     * @throws Exception 异常
     */
    void acceptArmoryAgents(List<AiAgentConfigTableVO> tables) throws Exception;

}
