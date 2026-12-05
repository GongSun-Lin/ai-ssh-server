package cn.csl.domain.agent.model.valobj.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * @Description:智能体类型枚举
 * @Author: 陈世流
 * @Date: 2026/11/27 16:32
 */
@RequiredArgsConstructor
@Getter
public enum AgentTypeEnum {
    Loop("循环执行智能体", "loop", "loopAgentNode"),
    Parallel("并行执行智能体", "parallel", "parallelAgentNode"),
    Sequential("顺序执行智能体", "sequential", "sequentialAgentNode"),
    ;

    private final String name;
    private final String type;
    private final String node;

    /**
     * 根据类型获取枚举
     *
     * @param type 类型
     * @return 枚举
     */
    public static AgentTypeEnum getType(String type) {
        if (type == null) {
            return null;
        }
        for (AgentTypeEnum agentTypeEnum : AgentTypeEnum.values()) {
            if (agentTypeEnum.getType().equals(type)) {
                return agentTypeEnum;
            }
        }
        return null;
    }
}
