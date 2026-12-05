package cn.csl.domain.agent.service.armory.matter.rag;

import cn.csl.domain.agent.model.valobj.AiAgentConfigTableVO;
import org.apache.commons.lang3.StringUtils;

/**
 * HYBRID 模式默认值与解析。
 *
 * <p>补充检索是 HYBRID 独有的兜底能力：预检索已经提供上下文，
 * 只有模型判断资料不足时才允许调用补充工具，并且每次 invocation 有调用次数上限。</p>
 *
 * @Author 陈世流
 */
public final class RagHybridSupport {

    public static final String DEFAULT_SUPPLEMENT_TOOL_NAME = "search_knowledge_base_more";
    public static final String DEFAULT_SUPPLEMENT_TOOL_DESCRIPTION =
            "补充检索工具。仅当预检索提供的资料不足以回答问题时才调用；不要重复检索已经提供过的内容。";
    public static final int DEFAULT_SUPPLEMENT_TOP_K = 8;
    public static final int DEFAULT_MAX_SUPPLEMENT_CALLS = 1;

    private RagHybridSupport() {
    }

    public static String supplementToolName(AiAgentConfigTableVO.Module.ChatModel.Rag rag) {
        return StringUtils.defaultIfBlank(rag.getSupplementToolName(), DEFAULT_SUPPLEMENT_TOOL_NAME);
    }

    public static String supplementToolDescription(AiAgentConfigTableVO.Module.ChatModel.Rag rag) {
        return StringUtils.defaultIfBlank(rag.getSupplementToolDescription(),
                DEFAULT_SUPPLEMENT_TOOL_DESCRIPTION);
    }

    public static int supplementTopK(AiAgentConfigTableVO.Module.ChatModel.Rag rag) {
        return rag.getSupplementTopK() > 0 ? rag.getSupplementTopK() : DEFAULT_SUPPLEMENT_TOP_K;
    }

    /**
     * 补充检索阈值；配置小于 0 时复用主检索阈值。
     */
    public static double supplementSimilarityThreshold(AiAgentConfigTableVO.Module.ChatModel.Rag rag) {
        return rag.getSupplementSimilarityThreshold() >= 0
                ? rag.getSupplementSimilarityThreshold()
                : rag.getSimilarityThreshold();
    }

    public static int maxSupplementCalls(AiAgentConfigTableVO.Module.ChatModel.Rag rag) {
        return rag.getMaxSupplementCalls() > 0
                ? rag.getMaxSupplementCalls()
                : DEFAULT_MAX_SUPPLEMENT_CALLS;
    }
}
