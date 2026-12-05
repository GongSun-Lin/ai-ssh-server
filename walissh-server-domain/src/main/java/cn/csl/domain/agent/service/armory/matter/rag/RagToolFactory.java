package cn.csl.domain.agent.service.armory.matter.rag;

import cn.csl.domain.agent.model.valobj.AiAgentConfigTableVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.ai.document.Document;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * RAG 工具模式工厂：把向量检索包装成 Spring AI {@link ToolCallback}。
 *
 * <p>生成的 ToolCallback 会继续走项目现有的
 * {@code ToolCallbacks.from -> SpringAiTool -> ADK BaseTool} 链路，
 * 由 ADK 交给模型决定是否调用。</p>
 *
 * @Author 陈世流
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RagToolFactory {

    private static final String DEFAULT_TOOL_NAME = "search_knowledge_base";
    private static final String DEFAULT_TOOL_DESCRIPTION = "检索知识库并返回相关片段";
    private static final String INPUT_SCHEMA = """
            {"type":"object","properties":{"query":{"type":"string","description":"需要检索的用户问题"}},"required":["query"]}
            """;

    private final RagRetriever ragRetriever;
    private final RagVectorStoreResolver vectorStoreResolver;

    /**
     * 构建 RAG 检索工具。
     *
     * @param rag RAG 配置
     * @return Spring AI 工具回调
     */
    public ToolCallback create(AiAgentConfigTableVO.Module.ChatModel.Rag rag) {
        VectorStore vectorStore = vectorStoreResolver.resolve(rag.getVectorStoreName());
        String toolName = StringUtils.defaultIfBlank(rag.getToolName(), DEFAULT_TOOL_NAME);
        String description = StringUtils.defaultIfBlank(rag.getToolDescription(), DEFAULT_TOOL_DESCRIPTION);

        log.info("RAG 工具模式启用: store={}, tool={}, topK={}",
                rag.getVectorStoreName(), toolName, rag.getTopK());

        return FunctionToolCallback
                .<RagSearchInput, String>builder(toolName, input -> retrieve(vectorStore, rag, input))
                .description(description)
                .inputType(RagSearchInput.class)
                .inputSchema(INPUT_SCHEMA)
                .build();
    }

    private String retrieve(VectorStore vectorStore,
                            AiAgentConfigTableVO.Module.ChatModel.Rag rag,
                            RagSearchInput input) {
        String query = input == null ? null : input.query();
        try {
            List<Document> documents = ragRetriever.search(vectorStore, rag, query);
            String formatted = ragRetriever.format(documents, rag.getMaxContentLength());
            return StringUtils.isBlank(formatted) ? "未检索到相关知识库内容。" : formatted;
        } catch (Exception e) {
            log.error("RAG 工具检索失败: store={}, query={}", rag.getVectorStoreName(), query, e);
            return "知识库检索失败，请基于已有信息回答，或稍后再试。";
        }
    }

    /**
     * 工具入参。
     */
    public record RagSearchInput(String query) {
    }
}
