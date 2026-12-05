package cn.csl.domain.agent.service.armory.matter.rag;

import cn.csl.domain.agent.model.valobj.AiAgentConfigTableVO;
import com.google.adk.tools.BaseTool;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

/**
 * HYBRID 模式补充检索工具工厂。
 *
 * @Author 陈世流
 */
@Service
@RequiredArgsConstructor
public class RagSupplementToolFactory {

    private final RagRetriever ragRetriever;
    private final RagVectorStoreResolver vectorStoreResolver;
    private final RagRetrievalContext retrievalContext;

    /**
     * 创建补充检索工具。
     *
     * @param rag RAG 配置
     * @return ADK BaseTool
     */
    public BaseTool create(AiAgentConfigTableVO.Module.ChatModel.Rag rag) {
        VectorStore vectorStore = vectorStoreResolver.resolve(rag.getVectorStoreName());
        return new RagSupplementTool(rag, vectorStore, ragRetriever, retrievalContext);
    }
}
