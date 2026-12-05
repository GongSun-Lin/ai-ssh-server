package cn.csl.domain.agent.model.valobj.enums;

/**
 * RAG 检索模式。
 *
 * @Author 陈世流
 */
public enum RagMode {
    /**
     * 不启用 RAG
     */
    NONE,
    /**
     * 工具模式：注册检索工具，由模型自行决定是否调用
     */
    TOOL,
    /**
     * 预检索模式：每轮用户提问前自动检索，并临时注入系统提示词
     */
    ALWAYS,
    /**
     * 混合模式：先预检索并注入上下文，同时注册一个受控的补充检索工具；
     * 仅当预检索资料不足时，模型才允许调用补充工具。
     */
    HYBRID,
}
