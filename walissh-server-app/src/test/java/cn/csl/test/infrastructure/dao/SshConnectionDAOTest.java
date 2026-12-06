package cn.csl.test.infrastructure.dao;

import cn.csl.domain.ssh.model.valobj.enums.AuthTypeEnum;
import cn.csl.domain.ssh.model.valobj.enums.SshConnectionStatusEnum;
import cn.csl.infrastructure.dao.SshConnectionMapper;
import cn.csl.domain.ssh.model.valobj.enums.YesNoEnum;
import cn.csl.infrastructure.dao.po.SshConnectionPO;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

/**
 * SSH连接配置DAO测试
 *
 * @author waissh dev
 */
@Slf4j
@SpringBootTest
public class SshConnectionDAOTest {
    @Resource
    private SshConnectionMapper sshConnectionMapper;

    /**
     * 测试：插入SSH连接配置
     */
    @Test
    public void test_insert() {
        // 构造测试数据
        SshConnectionPO po = SshConnectionPO.builder()
                .connectionId("test-insert-" + System.currentTimeMillis())
                .connectionName("测试连接-插入")
                .host("192.168.88.130")
                .port(22)
                .username("root")
                .authType(AuthTypeEnum.PASSWORD)
                .password("123456")
                .privateKey(null)
                .encrypted(YesNoEnum.YES)
                .status(SshConnectionStatusEnum.DISCONNECTED)
                .userId("default")
                .build();

        // 执行插入
        sshConnectionMapper.insert(po);

        log.info("测试结果：插入成功，主键ID:{}", po.getId());
    }

    /**
     * 测试：更新SSH连接配置
     */
    @Test
    public void test_update() {
        // 先插入一条数据
        String testConnectionId = "test-update-" + System.currentTimeMillis();
        SshConnectionPO insertPo = SshConnectionPO.builder()
                .connectionId(testConnectionId)
                .connectionName("测试连接-原始名称")
                .host("192.168.88.130")
                .port(22)
                .username("root")
                .authType(AuthTypeEnum.PASSWORD)
                .password("123456")
                .privateKey(null)
                .encrypted(YesNoEnum.YES)
                .status(SshConnectionStatusEnum.DISCONNECTED)
                .userId("default")
                .build();
        sshConnectionMapper.insert(insertPo);

        // 执行更新
        SshConnectionPO updatePo = SshConnectionPO.builder()
                .connectionId(testConnectionId)
                .connectionName("测试连接-更新后名称")
                .host("192.168.1.200")
                .port(2222)
                .username("updateduser")
                .authType(AuthTypeEnum.PRIVATE_KEY)
                .password(null)
                .privateKey("-----BEGIN RSA PRIVATE KEY-----")
                .encrypted(YesNoEnum.YES)
                .status(SshConnectionStatusEnum.DISCONNECTED)
                .userId("default")
                .build();
        sshConnectionMapper.updateById(updatePo);

        // 查询验证
        SshConnectionPO queryResult = sshConnectionMapper.queryByConnectionId(testConnectionId);

        log.info("测试结果：更新成功，{}", queryResult);
    }

    /**
     * 测试：根据连接ID查询配置
     */
    @Test
    public void test_queryByConnectionId() {
        // 执行查询（查询数据库已存在的测试数据）
        SshConnectionPO result = sshConnectionMapper.queryByConnectionId("0eb185a6c2964c50be6a8a4bf917c2c9");

        log.info("测试结果：查询成功，连接名称:{}, 主机:{}", result.getConnectionName(), result.getHost());
    }

    /**
     * 测试：根据连接ID删除配置（逻辑删除）
     */
    @Test
    public void test_delete() {
        // 先插入一条数据
        String testConnectionId = "test-delete-" + System.currentTimeMillis();
        SshConnectionPO insertPo = SshConnectionPO.builder()
                .connectionId(testConnectionId)
                .connectionName("测试连接-删除测试")
                .host("192.168.1.100")
                .port(22)
                .username("testuser")
                .authType(AuthTypeEnum.PASSWORD)
                .password("testPassword123")
                .privateKey(null)
                .encrypted(YesNoEnum.YES)
                .status(SshConnectionStatusEnum.DISCONNECTED)
                .userId("default")
                .build();
        sshConnectionMapper.insert(insertPo);

        // 验证数据存在
        SshConnectionPO beforeDelete = sshConnectionMapper.queryByConnectionId(testConnectionId);
        log.info("测试数据：{}", beforeDelete);

        // 执行删除（逻辑删除）
        sshConnectionMapper.deleteByConnectionId(testConnectionId);

        // 验证逻辑删除生效（查询会自动过滤deleted=1的数据）
        SshConnectionPO afterDelete = sshConnectionMapper.queryByConnectionId(testConnectionId);

        log.info("测试结果：逻辑删除成功，{}", afterDelete);
    }

    /**
     * 测试：根据用户ID查询配置列表
     */
    @Test
    public void test_queryListByUserId() {
        // 执行查询（查询数据库已存在的测试数据）
        List<SshConnectionPO> result = sshConnectionMapper.queryListByUserId("default");

        log.info("测试结果：查询成功，共{}条记录", result.size());
        result.forEach(po -> log.info("  - 连接:[{}], 主机:[{}], 用户名:[{}]",
                po.getConnectionName(), po.getHost(), po.getUsername()));
    }

}
