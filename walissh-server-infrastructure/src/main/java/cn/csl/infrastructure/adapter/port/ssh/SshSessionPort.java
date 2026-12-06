package cn.csl.infrastructure.adapter.port.ssh;

import cn.csl.domain.ssh.adapter.port.ISshSessionPort;
import com.jcraft.jsch.JSch;
import com.jcraft.jsch.JSchException;
import com.jcraft.jsch.Session;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * @Author 陈世流
 * @Date 2026/12/5 21:42
 * @Description: SSH 会话服务实现
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SshSessionPort implements ISshSessionPort {
    private final ConcurrentHashMap<String, Session> sessions = new ConcurrentHashMap<>();
    private final JSch jSch = new JSch();

    /**
     * 建立 SSH 连接
     *
     * @param connectionId 连接ID
     * @param host         主机地址
     * @param port         端口
     * @param username     用户名
     * @param password     密码
     * @param privateKey   私钥
     * @return 是否连接成功
     */
    @Override
    public boolean connect(String connectionId, String host, int port, String username, String password, String privateKey) {
        // 已存在活跃会话时直接复用，避免重复建立连接
        if (isConnected(connectionId)) {
            log.info("SSH会话已存在，复用连接 connectionId={}", connectionId);
            return true;
        }

        try {
            Session session = jSch.getSession(username, host, port);
            session.setConfig("StrictHostKeyChecking", "no");
            session.setTimeout(30000); // 30秒超时时间
            session.setConfig("ServerAliveInterval", "30");   // 每30秒发送keep-alive
            session.setConfig("ServerAliveCountMax", "3");     // 3次无响应才断开
            session.setTimeout(0); // 不设置socket超时，避免reader线程被误杀


            if (StringUtils.isNotBlank(privateKey)) {
                // 私钥先认证
                jSch.addIdentity(connectionId, privateKey.getBytes(), null, null);
            } else if (StringUtils.isNotBlank(password)) {
                // 密码认证
                session.setPassword(password);
            } else {
                log.error("SSH连接失败：未提供认证信息 connectionId={}", connectionId);
                return false;
            }

            session.connect();
            sessions.put(connectionId, session);
            log.info("SSH连接成功 connectionId={} host={}:{} user={}", connectionId, host, port, username);
            return true;
        } catch (JSchException e) {
            log.error("SSH连接失败 connectionId={} host={}:{} error={}", connectionId, host, port, e.getMessage());
            return false;
        }
    }

    /**
     * 断开 SSH 连接
     *
     * @param connectionId 连接ID
     */
    @Override
    public void disconnect(String connectionId) {
        Session session = sessions.remove(connectionId);
        if (session != null && session.isConnected()) {
            session.disconnect();
            log.info("SSH连接已断开 connectionId={}", connectionId);
        }
    }

    /**
     * 检查是否已连接
     *
     * @param connectionId 连接ID
     * @return 是否已连接
     */
    @Override
    public boolean isConnected(String connectionId) {
        Session session = sessions.get(connectionId);
        return session != null && session.isConnected();
    }

    /**
     * 获取会话
     *
     * @param connectionId 连接ID
     * @return JSch Session
     */
    public Session getSession(String connectionId) {
        return sessions.get(connectionId);
    }
}
