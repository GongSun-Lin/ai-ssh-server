package cn.csl.domain.agent.service.armory.matter.rag;

import cn.csl.domain.agent.model.valobj.AiAgentConfigTableVO;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

/**
 * RAG 预检索回调工厂。
 *
 * <p>ALWAYS / HYBRID 模式共用；检索状态由 {@link RagRetrievalContext} 按 invocationId 管理。</p>
 *
 * @Author 陈世流
 */
@Service
@RequiredArgsConstructor
public class RagCallbackFactory {

    private final RagRetriever ragRetriever;
    private final RagVectorStoreResolver vectorStoreResolver;
    private final RagRetrievalContext retrievalContext;

    /**
     * 创建预检索回调。
     *
     * @param rag RAG 配置
     * @return ADK beforeModel 回调
     */
    public RagBeforeModelCallback create(AiAgentConfigTableVO.Module.ChatModel.Rag rag) {
        VectorStore vectorStore = vectorStoreResolver.resolve(rag.getVectorStoreName());
        return new RagBeforeModelCallback(rag, vectorStore, ragRetriever, retrievalContext);
    }
}
