package cn.csl.domain.agent.model.valobj.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 大模型思考强度等级。
 *
 * <p>除 {@link #DISABLED} 外，枚举值最终映射为 OpenAI 兼容接口的
 * {@code reasoning_effort} 字段；{@link #DISABLED} 不对应 {@code reasoning_effort}，
 * 而是通过 DeepSeek 的 {@code thinking.type=disabled} 关闭思考。</p>
 *
 * @Author 陈世流
 */
@Getter
@RequiredArgsConstructor
public enum ThinkingLevel {
    /**
     * 关闭思考
     */
    DISABLED("关闭", null, false),
    /**
     * 低强度思考
     */
    LOW("低", "low", true),
    /**
     * 中等强度思考
     */
    MEDIUM("中", "medium", true),
    /**
     * 高强度思考
     */
    HIGH("高", "high", true),
    /**
     * 最大强度思考
     */
    MAX("最大", "max", true);

    /**
     * 展示文本
     */
    private final String label;

    /**
     * OpenAI 兼容协议的 reasoning_effort 取值；关闭思考时为 null
     */
    private final String reasoningEffort;

    /**
     * 是否开启思考
     */
    private final boolean thinkingEnabled;
}
