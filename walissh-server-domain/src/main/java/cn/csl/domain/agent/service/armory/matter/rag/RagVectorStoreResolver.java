package cn.csl.domain.agent.service.armory.matter.rag;

import cn.csl.types.exception.AgentException;
import cn.csl.types.utils.SpringContextUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.BeansException;
import org.springframework.stereotype.Component;

/**
 * 按 Bean 名称解析向量库。
 *
 * <p>智能体配置中的 {@code rag.vector-store-name} 对应 Spring 容器中的
 * {@link VectorStore} Bean 名称；向量库作为平台级单例复用，不允许按会话重建。</p>
 *
 * @Author 陈世流
 */
@Slf4j
@Component
public class RagVectorStoreResolver {

    /**
     * 按 Bean 名称获取向量库。
     *
     * @param beanName 向量库 Bean 名称
     * @return 向量库实例
     */
    public VectorStore resolve(String beanName) {
        if (StringUtils.isBlank(beanName)) {
            throw new AgentException("RAG 已启用，但未配置 vector-store-name");
        }
        try {
            VectorStore vectorStore = SpringContextUtils.getBean(beanName, VectorStore.class);
            if (vectorStore == null) {
                throw new AgentException("向量库 Bean 不存在或类型不匹配: " + beanName);
            }
            log.debug("RAG 使用向量库 Bean: {}", beanName);
            return vectorStore;
        } catch (AgentException e) {
            throw e;
        } catch (BeansException e) {
            throw new AgentException("向量库 Bean 不存在或类型不匹配: " + beanName, e);
        }
    }
}
