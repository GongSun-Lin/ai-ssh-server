package cn.csl.domain.agent.model.valobj.enums;

import com.fasterxml.jackson.annotation.JsonValue;
import com.google.genai.types.Part;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
@Getter
public enum AgentEventType {
    TEXT("text"), // AI 回答
    THOUGHT("thought"), // 思考过程
    TOOL_CALL("tool_call"), // 模型发起的工具调用
    TOOL_RESPONSE("tool_response"), // ADK 执行完工具的回包
    MULTIMODAL("multimodal"), // 图片/文件
    CODE("code"), // 代码执行
    ERROR("error"),
    DONE("done"),
    EMPTY("empty"),
    HEARTBEAT("heartbeat");


    @JsonValue
    private final String code;

    /**
     * 根据 Part 类型返回对应的 AgentEventType
     *
     * @param part Part 类型
     * @return 对应的 AgentEventType
     */
    public static AgentEventType typeOf(Part part) {
        if (part.functionCall().isPresent()) {
            return AgentEventType.TOOL_CALL;
        }
        if (part.functionResponse().isPresent()) {
            return AgentEventType.TOOL_RESPONSE;
        }
        if (part.inlineData().isPresent() || part.fileData().isPresent()) {
            return AgentEventType.MULTIMODAL;
        }
        if (part.executableCode().isPresent() || part.codeExecutionResult().isPresent()) {
            return AgentEventType.CODE;
        }
        if (part.text().isPresent()) {
            return part.thought().orElse(false) ? AgentEventType.THOUGHT : AgentEventType.TEXT;
        }
        return AgentEventType.EMPTY;
    }
}


