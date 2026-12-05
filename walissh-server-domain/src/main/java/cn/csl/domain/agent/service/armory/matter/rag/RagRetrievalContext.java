package cn.csl.domain.agent.service.armory.matter.rag;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * RAG 单次 invocation 的检索状态。
 *
 * <p>预检索回调和 HYBRID 补充检索工具共享同一份状态：</p>
 * <ul>
 *     <li>{@code preRetrievalCache}：同一轮提问的预检索结果，避免模型调用其他工具后重复检索；</li>
 *     <li>{@code supplementCache}：补充检索结果，避免相同 query 重复查询；</li>
 *     <li>{@code supplementCalls}：按 Agent 统计补充检索次数，超过上限后拒绝继续检索。</li>
 * </ul>
 *
 * <p>状态按 invocationId 隔离，并通过有界 LRU 控制内存；invocation 结束后无需显式清理。</p>
 *
 * @Author 陈世流
 */
@Component
public class RagRetrievalContext {

    /**
     * 最多保留的 invocation 状态数量
     */
    private static final int MAX_INVOCATION_STATES = 2048;

    private final Map<String, InvocationState> states = Collections.synchronizedMap(
            new LinkedHashMap<>(256, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, InvocationState> eldest) {
                    return size() > MAX_INVOCATION_STATES;
                }
            });

    /**
     * 获取指定 invocation 的状态。
     */
    public InvocationState state(String invocationId) {
        String key = StringUtils.defaultIfBlank(invocationId, "unknown");
        synchronized (states) {
            return states.computeIfAbsent(key, ignored -> new InvocationState());
        }
    }

    /**
     * 单次 invocation 内的检索状态。
     */
    public static class InvocationState {

        private final Map<String, String> preRetrievalCache = new ConcurrentHashMap<>();
        private final Map<String, String> supplementCache = new ConcurrentHashMap<>();
        private final Map<String, AtomicInteger> supplementCalls = new ConcurrentHashMap<>();

        public String getPreRetrieval(String agentName, String query) {
            return preRetrievalCache.get(key(agentName, query));
        }

        public void putPreRetrieval(String agentName, String query, String result) {
            preRetrievalCache.put(key(agentName, query), StringUtils.defaultString(result));
        }

        public String getSupplement(String agentName, String query) {
            return supplementCache.get(key(agentName, query));
        }

        public void putSupplement(String agentName, String query, String result) {
            supplementCache.put(key(agentName, query), StringUtils.defaultString(result));
        }

        /**
         * 尝试占用一次补充检索额度。
         *
         * @param agentName Agent 名称
         * @param maxCalls  单次 invocation 的最大调用次数
         * @return true 表示允许执行；false 表示额度已用完
         */
        public boolean tryAcquireSupplement(String agentName, int maxCalls) {
            AtomicInteger counter = supplementCalls.computeIfAbsent(
                    StringUtils.defaultString(agentName), ignored -> new AtomicInteger());
            return counter.incrementAndGet() <= maxCalls;
        }

        private static String key(String agentName, String query) {
            return StringUtils.defaultString(agentName) + "|" + StringUtils.defaultString(query);
        }
    }
}
