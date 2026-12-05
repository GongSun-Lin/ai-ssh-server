package cn.csl;

import cn.csl.types.utils.NetUtils;
import lombok.extern.slf4j.Slf4j;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.factory.annotation.Configurable;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.core.env.Environment;

import java.net.InetAddress;
import java.net.UnknownHostException;

@SpringBootApplication
@Configurable
@EnableAspectJAutoProxy(proxyTargetClass = true, exposeProxy = true)
@Slf4j
@MapperScan("cn.csl.infrastructure.dao")
public class Application {

    public static void main(String[] args) throws UnknownHostException {
        ConfigurableApplicationContext context = SpringApplication.run(Application.class, args);
        String host = NetUtils.getLocalHostIP();
        String port = context.getEnvironment().getProperty("server.port", "8101");
        String contextPath = context.getEnvironment().getProperty("server.servlet.context-path", "");
        Environment env = context.getEnvironment();
        String druidAllow = context.getEnvironment().getProperty("spring.datasource.druid.stat-view-servlet.allow", "127.0.0.1");
        String druidUsername = context.getEnvironment().getProperty("spring.datasource.druid.stat-view-servlet.login-username", "");
        String druidPassword = context.getEnvironment().getProperty("spring.datasource.druid.stat-view-servlet.login-password", "");
        String protocol = "http";
        if (env.getProperty("server.ssl.key-store") != null) {
            protocol = "https";
        }
        log.info("""
                        --/
                        ---------------------------------------------------------------------------------------
                        \t\
                        \uD83C\uDF89 Application '{}' is running! Access URLs:
                        \t\
                        \uD83D\uDE80 Local: \t\t{}://localhost:{}
                        \t\
                        \uD83C\uDF10 External: \t{}://{}:{}
                        \t\
                        \uD83D\uDCCB Profile(s): \t{}
                        \t\
                        \uD83D\uDCCA Druid监控: \t{}://localhost:{}{}/druid/index.html，允许访问范围为：{}，用户名：{}，密码：{}
                        \t\
                        ✅ 项目启动成功，\uD83D\uDCDA API Docs：http://{}:{}{}/doc.html
                        ---------------------------------------------------------------------------------------""",
                env.getProperty("spring.application.name"),
                protocol,
                env.getProperty("server.port"),
                protocol,
                InetAddress.getLocalHost().getHostAddress(),
                env.getProperty("server.port"),
                env.getActiveProfiles(),
                protocol,
                port,
                contextPath,
                druidAllow,
                druidUsername,
                druidPassword,
                host,
                port,
                contextPath);
    }

}
