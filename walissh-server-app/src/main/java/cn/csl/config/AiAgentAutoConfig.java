package cn.csl.config;

import cn.csl.domain.agent.model.valobj.properties.AiAgentAutoConfigProperties;
import cn.csl.domain.agent.model.valobj.properties.RagProperties;
import cn.csl.domain.agent.service.IArmoryService;
import cn.csl.types.exception.BusinessException;
import cn.csl.types.utils.GsonUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * @Author 陈世流
 * @Date 2026/11/26 09:49
 * @Description: AI Agent自动配置
 */
@Component
@Slf4j
@EnableConfigurationProperties({AiAgentAutoConfigProperties.class, RagProperties.class})
@RequiredArgsConstructor
public class AiAgentAutoConfig implements ApplicationListener<ApplicationReadyEvent> {
    private final AiAgentAutoConfigProperties properties;
    private final IArmoryService armoryService;
    private final AtomicBoolean initialized = new AtomicBoolean(false);


    /**
     * Handle an application event.
     *
     * @param event the event to respond to
     */
    @Override
    public void onApplicationEvent(ApplicationReadyEvent event) {
        // 保证装配链只执行一次
        if (!initialized.compareAndSet(false, true)) {
            return;
        }
        try {
            log.info("Ai Agent 智能体装配 {}", GsonUtils.toJson(properties.getTables().values()));
            armoryService.acceptArmoryAgents(new ArrayList<>(properties.getTables().values()));
        } catch (Exception e) {
            throw new BusinessException("AI Agent 智能体装配失败", e);
        }
    }

}
