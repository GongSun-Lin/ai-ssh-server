package cn.csl.test.domain.agent;

import cn.csl.domain.agent.service.armory.matter.rag.RagRetrievalContext;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证 HYBRID 模式共享检索状态：invocation 隔离、缓存与补充检索额度。
 *
 * @Author 陈世流
 */
class RagRetrievalContextTest {

    private final RagRetrievalContext context = new RagRetrievalContext();

    @Test
    @DisplayName("预检索缓存按 invocation 隔离")
    void preRetrievalCacheShouldBeIsolatedByInvocation() {
        context.state("inv-1").putPreRetrieval("onlyAgent", "怎么报销", "报销流程...");

        assertThat(context.state("inv-1").getPreRetrieval("onlyAgent", "怎么报销"))
                .isEqualTo("报销流程...");
        assertThat(context.state("inv-2").getPreRetrieval("onlyAgent", "怎么报销"))
                .isNull();
    }

    @Test
    @DisplayName("预检索空结果也会被缓存，避免同轮重复检索")
    void emptyPreRetrievalShouldBeCached() {
        context.state("inv-1").putPreRetrieval("onlyAgent", "你好", "");

        assertThat(context.state("inv-1").getPreRetrieval("onlyAgent", "你好")).isEmpty();
    }

    @Test
    @DisplayName("补充检索额度按 Agent 和 invocation 独立计数")
    void supplementBudgetShouldBeLimitedPerAgentAndInvocation() {
        RagRetrievalContext.InvocationState state = context.state("inv-1");

        assertThat(state.tryAcquireSupplement("onlyAgent", 2)).isTrue();
        assertThat(state.tryAcquireSupplement("onlyAgent", 2)).isTrue();
        assertThat(state.tryAcquireSupplement("onlyAgent", 2)).isFalse();

        // 另一个 Agent 不受影响
        assertThat(state.tryAcquireSupplement("otherAgent", 1)).isTrue();
    }
}
