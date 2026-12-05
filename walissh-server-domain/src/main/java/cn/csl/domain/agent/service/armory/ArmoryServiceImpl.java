package cn.csl.domain.agent.service.armory;


import cn.csl.domain.agent.model.entity.ArmoryCommandEntity;
import cn.csl.domain.agent.model.valobj.AiAgentConfigTableVO;
import cn.csl.domain.agent.model.valobj.AiAgentRegisterVO;
import cn.csl.domain.agent.service.IArmoryService;
import cn.csl.domain.agent.service.armory.factory.DefaultArmoryFactory;
import com.csl.wrench3.design.framework.tree.StrategyHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * @Description: 装配服务实现
 * @Author: 陈世流
 * @Date: 2026/11/27 18:59
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ArmoryServiceImpl implements IArmoryService {

    private final DefaultArmoryFactory defaultArmoryFactory;
    /**
     * @param tables
     * @return void
     * @Description: 接收装配代理
     * @Author: 陈世流
     * @Date: 2026/11/27 18:58
     */
    @Override
    public void acceptArmoryAgents(List<AiAgentConfigTableVO> tables) throws Exception {
        for (AiAgentConfigTableVO table : tables) {
            StrategyHandler<ArmoryCommandEntity, DefaultArmoryFactory.DynamicContext, AiAgentRegisterVO> handler = defaultArmoryFactory.armoryStrategyHandler();
            handler.apply(
                    ArmoryCommandEntity.builder()
                            .aiAgentConfigTableVO(table)
                            .build(),
                    new DefaultArmoryFactory.DynamicContext());
        }
    }

}
