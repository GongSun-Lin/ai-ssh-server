package cn.csl.infrastructure.adapter.port.agent;

import com.google.adk.sessions.BaseSessionService;
import com.google.adk.sessions.InMemorySessionService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * ADK SessionService 装配。
 *
 * <pre>
 * adk.session.store=mysql   使用 MySQL（默认）
 * adk.session.store=memory  使用进程内实现（本地/单元测试兜底）
 * </pre>
 */
@Configuration(proxyBeanMethods = false)
public class AdkSessionServiceConfig {

    @Bean
    @ConditionalOnProperty(name = "adk.session.store", havingValue = "mysql", matchIfMissing = true)
    public BaseSessionService mysqlSessionService(MysqlSessionStore store) {
        return new MysqlSessionService(store);
    }

    @Bean
    @ConditionalOnProperty(name = "adk.session.store", havingValue = "memory")
    public BaseSessionService memorySessionService() {
        return new InMemorySessionService();
    }
}
