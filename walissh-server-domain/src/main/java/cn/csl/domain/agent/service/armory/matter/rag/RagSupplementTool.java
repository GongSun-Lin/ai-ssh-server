package cn.csl.domain.agent.service.armory.matter.rag;

import cn.csl.domain.agent.model.valobj.AiAgentConfigTableVO;
import com.google.adk.tools.BaseTool;
import com.google.adk.tools.ToolContext;
import com.google.genai.types.FunctionDeclaration;
import com.google.genai.types.Schema;
import com.google.genai.types.Type;
import io.reactivex.rxjava3.core.Single;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * HYBRID 模式的补充检索工具。
 *
 * <p>与普通工具模式不同，本工具直接实现 ADK {@link BaseTool}，
 * 而不是包装成 Spring AI {@code ToolCallback}。原因是补充检索需要读取
 * {@link ToolContext#invocationId()} 来复用预检索缓存并统计调用次数，
 * 而现有的 {@code SpringAiTool} 适配器不会向 Spring AI ToolCallback 传递 ToolContext。</p>
 *
 * <p>约束：</p>
 * <ul>
 *     <li>如果模型用与预检索相同的 query 再次检索，不再查库，直接提示使用已有上下文；</li>
 *     <li>相同补充 query 复用本次 invocation 的缓存；</li>
 *     <li>每次 invocation 最多调用 {@code maxSupplementCalls} 次，默认 1 次。</li>
 * </ul>
 *
 * @Author 陈世流
 */
@Slf4j
public class RagSupplementTool extends BaseTool {

    private static final String QUERY_PARAM = "query";

    private final AiAgentConfigTableVO.Module.ChatModel.Rag rag;
    private final VectorStore vectorStore;
    private final RagRetriever ragRetriever;
    private final RagRetrievalContext retrievalContext;
    private final FunctionDeclaration declaration;

    public RagSupplementTool(AiAgentConfigTableVO.Module.ChatModel.Rag rag,
                             VectorStore vectorStore,
                             RagRetriever ragRetriever,
                             RagRetrievalContext retrievalContext) {
        super(RagHybridSupport.supplementToolName(rag),
                RagHybridSupport.supplementToolDescription(rag));
        this.rag = rag;
        this.vectorStore = vectorStore;
        this.ragRetriever = ragRetriever;
        this.retrievalContext = retrievalContext;
        this.declaration = buildDeclaration(name(), description());
    }

    @Override
    public Optional<FunctionDeclaration> declaration() {
        return Optional.of(declaration);
    }

    @Override
    public Single<Map<String, Object>> runAsync(Map<String, Object> args, ToolContext toolContext) {
        return Single.fromCallable(() -> execute(args, toolContext));
    }

    private Map<String, Object> execute(Map<String, Object> args, ToolContext toolContext) {
        Object rawQuery = args == null ? null : args.get(QUERY_PARAM);
        String query = rawQuery == null ? null : StringUtils.trimToNull(String.valueOf(rawQuery));
        if (query == null) {
            return result("检索问题不能为空。");
        }

        String invocationId = toolContext == null ? "unknown" : toolContext.invocationId();
        String agentName = toolContext == null ? "unknown" : toolContext.agentName();
        RagRetrievalContext.InvocationState state = retrievalContext.state(invocationId);
        log.info("RAG 补充检索: agent={}, invocation={}, query={}", agentName, invocationId, query);

        // 1. 与预检索完全相同的问题：不再查库，直接使用已注入的上下文
        String preRetrieval = state.getPreRetrieval(agentName, query);
        if (StringUtils.isNotBlank(preRetrieval)) {
            return result("该查询与预检索内容相同，结果已在 <knowledge_base> 中提供，"
                    + "请直接使用，不要重复检索。");
        }

        // 2. 本次 invocation 内已经补充检索过：复用结果
        String cached = state.getSupplement(agentName, query);
        if (cached != null) {
            return result(StringUtils.isBlank(cached)
                    ? "该补充查询已检索过，未找到相关内容。"
                    : "该补充查询已检索过，结果如下：\n" + cached);
        }

        // 3. 补充检索额度限制
        int maxCalls = RagHybridSupport.maxSupplementCalls(rag);
        if (!state.tryAcquireSupplement(agentName, maxCalls)) {
            return result("补充检索次数已用完，请基于已有资料回答，不要继续检索。");
        }

        // 4. 执行补充检索
        try {
            List<Document> documents = ragRetriever.search(
                    vectorStore,
                    rag.getVectorStoreName(),
                    query,
                    RagHybridSupport.supplementTopK(rag),
                    RagHybridSupport.supplementSimilarityThreshold(rag));
            String formatted = ragRetriever.format(documents, rag.getMaxContentLength());
            state.putSupplement(agentName, query, formatted);
            log.info("RAG 补充检索完成: agent={}, invocation={}, hits={}, chars={}",
                    agentName, invocationId, documents.size(), formatted.length());
            return result(StringUtils.isBlank(formatted) ? "未检索到相关知识库内容。" : formatted);
        } catch (Exception e) {
            log.error("RAG 补充检索失败: store={}, query={}", rag.getVectorStoreName(), query, e);
            return result("知识库补充检索失败，请基于已有信息回答。");
        }
    }

    private static Map<String, Object> result(String text) {
        return Map.of("result", text);
    }

    private static FunctionDeclaration buildDeclaration(String name, String description) {
        Schema querySchema = Schema.builder()
                .type(Type.Known.STRING)
                .description("需要补充检索的用户问题，尽量保留原始语义")
                .build();
        Schema parameters = Schema.builder()
                .type(Type.Known.OBJECT)
                .properties(Map.of(QUERY_PARAM, querySchema))
                .required(List.of(QUERY_PARAM))
                .build();
        return FunctionDeclaration.builder()
                .name(name)
                .description(description)
                .parameters(parameters)
                .build();
    }
}
