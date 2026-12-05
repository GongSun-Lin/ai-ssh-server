package cn.csl.domain.agent.service.armory.matter.skill.impl;

import cn.csl.domain.agent.model.valobj.AiAgentConfigTableVO;
import cn.csl.domain.agent.model.valobj.enums.ToolSkillsType;
import cn.csl.domain.agent.service.armory.matter.skill.IToolSkillsCreateService;
import lombok.extern.slf4j.Slf4j;
import org.springaicommunity.agent.tools.SkillsTool;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * @Author 陈世流
 * @Date 2026/11/30 19:15
 * @Description:
 */
@Slf4j
@Service
public class ToolSkillsCreateServiceImpl implements IToolSkillsCreateService {
    /**
     * 构建 tool skill
     *
     * @param toolSkills
     * @return
     */
    @Override
    public ToolCallback[] buildToolCallbacks(AiAgentConfigTableVO.Module.ChatModel.ToolSkills toolSkills) {
        ToolSkillsType type = toolSkills.getType();
        String path = toolSkills.getPath();
        List<ToolCallback> toolCallbackList = new ArrayList<>();

        // 判断 tool skill 类型是否为目录形式
        if (ToolSkillsType.DIRECTORY.equals(type)) {
            ToolCallback toolCallback = SkillsTool.builder()
                    .addSkillsDirectory(path)
                    .build();
            toolCallbackList.add(toolCallback);
        }

        // 判断 tool skill 类型是否为资源形式
        if (ToolSkillsType.RESOURCE.equals(type)) {
            ToolCallback toolCallback = SkillsTool.builder()
                    .addSkillsResource(new ClassPathResource(path))
                    .build();
            toolCallbackList.add(toolCallback);
        }

        return toolCallbackList.toArray(new ToolCallback[0]);
    }
}
