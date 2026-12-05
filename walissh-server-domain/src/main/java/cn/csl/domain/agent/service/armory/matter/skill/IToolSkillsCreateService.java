package cn.csl.domain.agent.service.armory.matter.skill;

import cn.csl.domain.agent.model.valobj.AiAgentConfigTableVO;
import org.springframework.ai.tool.ToolCallback;

/**
 * @Author 陈世流
 * @Date 2026/11/30 19:15
 * @Description: skill 构建服务接口
 */
public interface IToolSkillsCreateService {
    /**
     * 构建 tool skill
     * @param toolSkills
     * @return
     */
    ToolCallback[] buildToolCallbacks(AiAgentConfigTableVO.Module.ChatModel.ToolSkills toolSkills);
}
