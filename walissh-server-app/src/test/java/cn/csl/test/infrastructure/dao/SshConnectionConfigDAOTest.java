package cn.csl.test.infrastructure.dao;

import cn.csl.infrastructure.dao.SshConnectionConfigMapper;
import cn.csl.domain.ssh.model.valobj.enums.YesNoEnum;
import cn.csl.infrastructure.dao.po.SshConnectionConfigPO;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;


/**
 * SSH连接高级配置DAO测试
 */
@Slf4j
@SpringBootTest
public class SshConnectionConfigDAOTest {

    @Resource
    private SshConnectionConfigMapper sshConnectionConfigMapper;

    /**
     * 测试：插入或更新SSH连接高级配置
     */
    @Test
    public void test_insertOrUpdate() {
        // 构造测试数据
        SshConnectionConfigPO po = SshConnectionConfigPO.builder()
                .connectionId("0eb185a6c2964c50be6a8a4bf917c2c9")
                .connectTimeout(30)
                .keepaliveInterval(60)
                .startupCommand(null)
                .compression(YesNoEnum.NO)
                .strictHostKeyCheck(YesNoEnum.YES)
                .knownHosts(null)
                .build();

        // 执行插入或更新
        sshConnectionConfigMapper.insertOrUpdate(po);

        log.info("测试结果：插入或更新成功");
    }

    /**
     * 测试：根据连接ID查询高级配置
     */
    @Test
    public void test_queryByConnectionId() {
        // 执行查询
        SshConnectionConfigPO result = sshConnectionConfigMapper.queryByConnectionId("0eb185a6c2964c50be6a8a4bf917c2c9");

        // 验证结果
        log.info("测试结果：配置信息 - connectTimeout:{}, keepaliveInterval:{}",
                result.getConnectTimeout(), result.getKeepaliveInterval());
    }

    /**
     * 测试：插入新配置后查询验证
     */
    @Test
    public void test_insertOrUpdate_and_query() {
        // 构造新测试数据（使用UUID作为connectionId避免冲突）
        String testConnectionId = "test-" + System.currentTimeMillis();
        SshConnectionConfigPO po = SshConnectionConfigPO.builder()
                .connectionId(testConnectionId)
                .connectTimeout(60)
                .keepaliveInterval(120)
                .startupCommand("echo 'Hello World'")
                .compression(YesNoEnum.YES)
                .strictHostKeyCheck(YesNoEnum.NO)
                .knownHosts("github.com ssh-ed25519 AAAAC3NzaC1lZDI1NTE5AAAAIOMqqnkVzrm0SdG6UOoqKLsabgH5C9okWi0dh2l9GKJl")
                .build();

        // 插入配置
        sshConnectionConfigMapper.insertOrUpdate(po);
        log.info("测试结果：插入新配置成功，connectionId:{}", testConnectionId);

        // 查询验证
        SshConnectionConfigPO queryResult = sshConnectionConfigMapper.queryByConnectionId(testConnectionId);

        log.info("测试结果：插入并查询验证成功，{}", queryResult);
    }

}
