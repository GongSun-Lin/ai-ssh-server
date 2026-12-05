package cn.csl.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.BlockAttackInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import cn.csl.infrastructure.dao.interceptor.MyBatisSqlLogInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MyBatis Plus 配置
 */
@Configuration
public class MyBatisPlusConfig {

    /**
     * 拦截器配置
     *
     * @return
     */
    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        // 分页插件
        PaginationInnerInterceptor pagination = new PaginationInnerInterceptor(DbType.MYSQL);
        pagination.setMaxLimit(500L);   // 每页最多 500 条
        pagination.setOverflow(true);   // 页码溢出时回到第 1 页
        // 分页插件
        interceptor.addInnerInterceptor(pagination);

        // 乐观锁拦截器 给需要实现乐观锁的字段使用 @Version 注解即可
        interceptor.addInnerInterceptor(new OptimisticLockerInnerInterceptor());
        // 阻击拦截器，专门用于防止恶意的全表更新和删除操作
        interceptor.addInnerInterceptor(new BlockAttackInnerInterceptor());
        return interceptor;
    }

    /**
     * 注册自定义 MyBatis SQL 拦截器
     */
    @Bean
    public MyBatisSqlLogInterceptor myBatisSqlInterceptor() {
        return new MyBatisSqlLogInterceptor();
    }
}