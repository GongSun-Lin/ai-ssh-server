package cn.csl.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * 雪花算法 ID 生成器启动检查
 */
@Component
@Slf4j
public class IdGeneratorStartupChecker implements ApplicationRunner {

    @Value("${mybatis-plus.global-config.sequence.worker-id:0}")
    private long workerId;
    @Value("${mybatis-plus.global-config.sequence.datacenter-id:0}")
    private long datacenterId;

    @Override
    public void run(ApplicationArguments args) {
        log.info("当前实例雪花ID配置: workerId={}, datacenterId={}",
                workerId, datacenterId);
        if (workerId == 0 && datacenterId == 0) {
            log.warn("生产环境 workerId 和 datacenterId 使用了默认值 0，多实例部署可能产生重复主键！");
        }
    }
}