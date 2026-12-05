package cn.csl.domain.agent.service.armory;

import cn.csl.domain.agent.model.entity.ArmoryCommandEntity;
import cn.csl.domain.agent.model.valobj.AiAgentRegisterVO;
import cn.csl.domain.agent.service.armory.factory.DefaultArmoryFactory;
import cn.csl.types.utils.SpringContextUtils;
import com.csl.wrench3.design.framework.tree.AbstractMultiThreadStrategyRouter;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeoutException;

/**
 * @Author 陈世流
 * @Date 2026/11/26 16:09
 * @Description: 抽象支持类
 */
public abstract class AbstractArmorySupport extends AbstractMultiThreadStrategyRouter<ArmoryCommandEntity, DefaultArmoryFactory.DynamicContext, AiAgentRegisterVO> {

    /**
     * 异步加载数据(模板方法,由子类按需实现)。
     *
     * <p>典型实现:通过 {@code CompletableFuture.supplyAsync(...)} 并行发起多个
     * 远程/本地查询,{@code CompletableFuture.allOf(...).join()} 等待全部完成后,
     * 将结果通过 {@code setValue} 写入 {@link com.csl.wrench3.design.framework.tree.Context},供 {@link #doApply}
     * 业务处理与 {@link #get} 选路时读取。不需要异步能力的节点无需重写(默认空实现)。</p>
     *
     * @param requestParameter 入参
     * @param dynamicContext   上下文(异步加载结果的写入位置)
     * @throws ExecutionException   异步任务执行异常
     * @throws InterruptedException 当前线程被中断
     * @throws TimeoutException     异步任务等待超时
     */
    @Override
    protected void multiThread(ArmoryCommandEntity requestParameter, DefaultArmoryFactory.DynamicContext dynamicContext) throws ExecutionException, InterruptedException, TimeoutException {

    }

    @SuppressWarnings("unchecked")
    public <T> T getBean(String beanName) {
        return (T) SpringContextUtils.getBean(beanName);
    }

    /**
     * 通用的Bean注册方法
     *
     * @param beanName  Bean名称
     * @param beanClass Bean类型
     * @param <T>       Bean类型
     */
    protected <T> void registerBean(String beanName, Class<T> beanClass, T beanInstance) {
        SpringContextUtils.registerBean(beanName, beanClass, beanInstance);
    }
}
