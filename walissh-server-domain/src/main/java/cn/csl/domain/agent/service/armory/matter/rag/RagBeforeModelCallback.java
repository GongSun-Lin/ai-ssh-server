package cn.csl.domain.agent.service.armory.matter.rag;

import cn.csl.domain.agent.model.valobj.AiAgentConfigTableVO;
import cn.csl.domain.agent.model.valobj.enums.RagMode;
import com.google.adk.agents.CallbackContext;
import com.google.adk.agents.Callbacks;
import com.google.adk.models.LlmRequest;
import com.google.adk.models.LlmResponse;
import com.google.genai.types.Content;
import com.google.genai.types.Part;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * RAG 预检索回调（{@code mode=ALWAYS / HYBRID}）。
 *
 * <p>每次模型调用前，用当前用户问题检索知识库，并通过
 * {@link LlmRequest.Builder#appendInstructions(List)} 把结果临时追加到系统提示词。
 * 这里不会修改 ADK 的会话 contents，因此检索内容不会写入会话历史，也不会在回放时重复出现。</p>
 *
 * <p>同一次 invocation 内模型可能因为调用其他工具而多次进入本回调，
 * 因此检索结果通过 {@link RagRetrievalContext} 按 invocationId 缓存，避免重复 embedding 和向量查询。</p>
 *
 * @Author 陈世流
 */
@Slf4j
public class RagBeforeModelCallback implements Callbacks.BeforeModelCallbackSync {

    private final AiAgentConfigTableVO.Module.ChatModel.Rag rag;
    private final VectorStore vectorStore;
    private final RagRetriever ragRetriever;
    private final RagRetrievalContext retrievalContext;

    public RagBeforeModelCallback(AiAgentConfigTableVO.Module.ChatModel.Rag rag,
                                  VectorStore vectorStore,
                                  RagRetriever ragRetriever,
                                  RagRetrievalContext retrievalContext) {
        this.rag = rag;
        this.vectorStore = vectorStore;
        this.ragRetriever = ragRetriever;
        this.retrievalContext = retrievalContext;
    }

    @Override
    public Optional<LlmResponse> call(CallbackContext callbackContext,
                                      LlmRequest.Builder requestBuilder) {
        String query = extractUserText(callbackContext.userContent());
        if (StringUtils.isBlank(query)) {
            return Optional.empty();
        }

        String agentName = callbackContext.agentName();
        RagRetrievalContext.InvocationState state =
                retrievalContext.state(callbackContext.invocationId());
        String knowledge = state.getPreRetrieval(agentName, query);
        if (knowledge == null) {
            try {
                List<Document> documents = ragRetriever.search(vectorStore, rag, query);
                knowledge = ragRetriever.format(documents, rag.getMaxContentLength());
            } catch (Exception e) {
                log.warn("RAG 预检索失败，本轮降级为普通回答: store={}, query={}",
                        rag.getVectorStoreName(), query, e);
                knowledge = "";
            }
            state.putPreRetrieval(agentName, query, knowledge);
        }

        if (StringUtils.isBlank(knowledge)) {
            // HYBRID 下即使预检索为空，也提示模型可以走补充检索；
            // ALWAYS 下保持不注入，避免每轮往 system prompt 里塞无效内容。
            if (RagMode.HYBRID == rag.getMode()) {
                requestBuilder.appendInstructions(List.of(buildHybridEmptyInstruction()));
                log.info("RAG 预检索未命中，HYBRID 模式提示模型可补充检索: agent={}, invocation={}",
                        agentName, callbackContext.invocationId());
            }
            return Optional.empty();
        }

        requestBuilder.appendInstructions(List.of(buildInstruction(knowledge)));
        log.info("RAG 预检索注入完成: mode={}, agent={}, invocation={}, chars={}",
                rag.getMode(), agentName, callbackContext.invocationId(), knowledge.length());
        return Optional.empty();
    }

    /**
     * 构造临时系统提示词。
     */
    private String buildInstruction(String knowledge) {
        String base = """
                <knowledge_base>
                %s
                </knowledge_base>

                以上内容来自知识库预检索，请优先依据这些资料回答。
                """.formatted(knowledge);

        if (RagMode.HYBRID == rag.getMode()) {
            return base + """
                    如果资料不足以回答问题，可以调用 %s 做一次补充检索；
                    不要重复检索已经提供的内容，也不要声称你正在调用检索工具。
                    """.formatted(RagHybridSupport.supplementToolName(rag));
        }
        return base + """
                如果资料不足以回答问题，请明确说明，不要编造。
                不要声称你正在调用检索工具。
                """;
    }

    /**
     * HYBRID 预检索为空时的提示词：明确告诉模型可以走补充检索。
     */
    private String buildHybridEmptyInstruction() {
        return """
                预检索未找到相关知识库内容。
                如果问题涉及公司制度、产品文档、FAQ 或内部资料，可以调用 %s 做一次补充检索；
                如果问题与知识库无关，请直接回答。
                """.formatted(RagHybridSupport.supplementToolName(rag));
    }

    /**
     * 提取当前用户消息中的文本 part；附件、functionResponse 等没有 text 的 part 会被忽略。
     */
    private static String extractUserText(Optional<Content> userContent) {
        return userContent.map(content -> content.parts().orElse(List.of()).stream()
                .map(Part::text)
                .flatMap(Optional::stream)
                .filter(StringUtils::isNotBlank)
                .collect(Collectors.joining("\n"))).orElse("");
    }
}
