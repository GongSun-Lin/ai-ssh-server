package cn.csl.domain.agent.service.runtime;

import cn.csl.domain.agent.model.entity.ArmoryCommandEntity;
import cn.csl.domain.agent.model.valobj.AiAgentRegisterVO;
import cn.csl.domain.agent.service.armory.factory.DefaultArmoryFactory;
import cn.csl.types.enums.common.ResponseCode;
import cn.csl.types.exception.AgentException;
import com.google.adk.runner.Runner;
import com.google.adk.sessions.GetSessionConfig;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 按会话创建/缓存智能体运行时。
 *
 * <p>Agent 级模板仍由启动时的装配链生成（MCP/skills 等共享工具只建一次）；
 * 每个会话通过本服务重建一次 LlmAgent + Runner，使本地工具按
 * userId/sessionId 使用独立的工作区和记忆目录。</p>
 *
 * <p><b>Runner 缓存只是运行时缓存，不是会话事实来源。</b>会话数据在
 * {@link com.google.adk.sessions.BaseSessionService}（MySQL 或内存）里；
 * 进程重启、缓存淘汰或换节点后，本缓存可能为空，此时按同一
 * (agentId,userId,sessionId) 重建 Runner 即可，不能据此判定会话不存在。</p>
 *
 * @Author 陈世流
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AgentRunnerService {

    /**
     * 空闲运行时保留时长；超过后可被清理。仅影响 Runner 实例，不影响会话数据。
     */
    private static final long IDLE_TTL_MILLIS = Duration.ofHours(12).toMillis();

    /**
     * 运行时缓存上限，超过后触发空闲清理
     */
    private static final int MAX_RUNNERS = 2000;

    private final DefaultArmoryFactory defaultArmoryFactory;

    private final Map<String, RunnerHolder> runners = new ConcurrentHashMap<>();

    /**
     * 创建并缓存会话级运行时。
     *
     * @param agentId   智能体 ID
     * @param userId    用户 ID
     * @param sessionId 会话 ID（由调用方预先生成，便于确定工作目录）
     * @return 会话级 runner
     */
    public Runner createRunner(String agentId, String userId, String sessionId) {
        String key = key(agentId, userId, sessionId);
        RunnerHolder existing = runners.get(key);
        if (existing != null) {
            existing.touch();
            return existing.runner();
        }

        AiAgentRegisterVO template = defaultArmoryFactory.getAiAgentRegisterVO(agentId);
        if (template == null) {
            throw new AgentException("智能体不存在: " + agentId);
        }
        if (template.getConfig() == null) {
            throw new AgentException("智能体运行时配置缺失，请重新装配: " + agentId);
        }

        // 复用模板的 ChatModel / OpenAIClient / 共享工具，只重建与作用域相关的部分
        DefaultArmoryFactory.DynamicContext dynamicContext = new DefaultArmoryFactory.DynamicContext();
        dynamicContext.setOpenAiClient(template.getOpenAiClient());
        dynamicContext.setChatModel(template.getChatModel());
        dynamicContext.setSharedToolCallbacks(template.getSharedToolCallbacks());
        dynamicContext.setUserId(userId);
        dynamicContext.setSessionId(sessionId);
        dynamicContext.setSessionScoped(true);

        try {
            AiAgentRegisterVO built = defaultArmoryFactory.armoryStrategyHandler().apply(
                    ArmoryCommandEntity.builder()
                            .aiAgentConfigTableVO(template.getConfig())
                            .build(),
                    dynamicContext);

            RunnerHolder holder = new RunnerHolder(built.getRunner(), built.getCloseables());
            RunnerHolder previous = runners.putIfAbsent(key, holder);
            if (previous != null) {
                // 并发创建时让位给已存在的运行时，关闭本次新建的线程池等资源
                holder.close();
                previous.touch();
                evictIdleIfNeeded();
                return previous.runner();
            }
            evictIdleIfNeeded();
            log.info("按会话创建运行时: agentId={}, userId={}, sessionId={}", agentId, userId, sessionId);
            return holder.runner();
        } catch (AgentException e) {
            closeQuietly(dynamicContext.getCloseables());
            throw e;
        } catch (Exception e) {
            closeQuietly(dynamicContext.getCloseables());
            throw new AgentException("创建会话运行时失败: " + agentId + "/" + userId + "/" + sessionId, e);
        }
    }

    /**
     * 获取会话级运行时；缓存未命中时按同一 sessionId 重建。
     *
     * <p>重建后校验会话是否真的存在：会话在 MySQL 里存在则直接使用；
     * 不存在则清理缓存并抛出业务异常，避免把裸 IllegalArgumentException
     * 从 Runner 暴露给接口层。</p>
     */
    public Runner getRunner(String agentId, String userId, String sessionId) {
        String key = key(agentId, userId, sessionId);
        RunnerHolder holder = runners.get(key);
        if (holder != null) {
            holder.touch();
            return holder.runner();
        }

        // 运行时被回收 / 进程重启 / 换节点：重建，会话数据仍在 SessionService 中
        Runner runner = createRunner(agentId, userId, sessionId);

        AiAgentRegisterVO template = defaultArmoryFactory.getAiAgentRegisterVO(agentId);
        if (template == null) {
            removeAndClose(key);
            throw new AgentException(ResponseCode.E0001);
        }

        // numRecentEvents=0 只校验会话元数据，不加载事件列表
        boolean sessionExists = !runner.sessionService()
                .getSession(template.getAppName(), userId, sessionId,
                        Optional.of(GetSessionConfig.builder().numRecentEvents(0).build()))
                .isEmpty()
                .blockingGet();

        if (!sessionExists) {
            removeAndClose(key);
            throw new AgentException(ResponseCode.SESSION_NOT_FOUND);
        }
        return runner;
    }

    /**
     * 删除会话后清理运行时缓存，避免继续持有已删除会话的 Runner。
     */
    public void removeRunner(String agentId, String userId, String sessionId) {
        removeAndClose(key(agentId, userId, sessionId));
    }

    /**
     * 应用关闭时释放所有会话运行时持有的资源（如子代理线程池）。
     */
    @PreDestroy
    public void shutdown() {
        runners.values().forEach(RunnerHolder::close);
        runners.clear();
    }

    private void removeAndClose(String key) {
        RunnerHolder holder = runners.remove(key);
        if (holder != null) {
            holder.close();
        }
    }

    private static void closeQuietly(List<AutoCloseable> closeables) {
        if (closeables == null) {
            return;
        }
        for (AutoCloseable closeable : closeables) {
            if (closeable == null) {
                continue;
            }
            try {
                closeable.close();
            } catch (Exception e) {
                log.warn("关闭会话运行时资源失败", e);
            }
        }
    }

    private static String key(String agentId, String userId, String sessionId) {
        return agentId + "|" + userId + "|" + sessionId;
    }

    private void evictIdleIfNeeded() {
        if (runners.size() < MAX_RUNNERS) {
            return;
        }
        long cutoff = System.currentTimeMillis() - IDLE_TTL_MILLIS;
        int before = runners.size();
        Iterator<Map.Entry<String, RunnerHolder>> iterator = runners.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, RunnerHolder> entry = iterator.next();
            if (entry.getValue().lastAccess() < cutoff) {
                entry.getValue().close();
                iterator.remove();
            }
        }
        log.warn("会话运行时数量达到上限 {}，清理空闲实例 {} 个，当前 {} 个",
                MAX_RUNNERS, before - runners.size(), runners.size());
    }

    /**
     * 运行时包装：记录最后访问时间，并持有需要随运行时关闭的资源。
     */
    private static final class RunnerHolder {

        private final Runner runner;

        private final List<AutoCloseable> closeables;

        private final AtomicBoolean closed = new AtomicBoolean(false);

        private final AtomicLong lastAccess = new AtomicLong(System.currentTimeMillis());

        private RunnerHolder(Runner runner, List<AutoCloseable> closeables) {
            this.runner = runner;
            this.closeables = closeables == null ? List.of() : List.copyOf(closeables);
        }

        private Runner runner() {
            return runner;
        }

        private void touch() {
            lastAccess.set(System.currentTimeMillis());
        }

        private long lastAccess() {
            return lastAccess.get();
        }

        private void close() {
            if (!closed.compareAndSet(false, true)) {
                return;
            }
            closeQuietly(closeables);
        }
    }
}
