package cn.csl.infrastructure.dao.interceptor;

import lombok.extern.slf4j.Slf4j;
import org.apache.ibatis.cache.CacheKey;
import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.mapping.ParameterMapping;
import org.apache.ibatis.plugin.Interceptor;
import org.apache.ibatis.plugin.Intercepts;
import org.apache.ibatis.plugin.Invocation;
import org.apache.ibatis.plugin.Signature;
import org.apache.ibatis.reflection.MetaObject;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.ResultHandler;
import org.apache.ibatis.session.RowBounds;
import org.apache.ibatis.type.TypeHandlerRegistry;
import org.springframework.util.StopWatch;

import java.text.DateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;

@Slf4j
@Intercepts({
        @Signature(type = Executor.class, method = "query",
                args = {MappedStatement.class, Object.class, RowBounds.class, ResultHandler.class}),
        @Signature(type = Executor.class, method = "query",
                args = {MappedStatement.class, Object.class, RowBounds.class, ResultHandler.class, CacheKey.class,
                        BoundSql.class}),
        @Signature(type = Executor.class, method = "update",
                args = {MappedStatement.class, Object.class})
})
public class MyBatisSqlLogInterceptor implements Interceptor {

    /**
     * 慢查询阈值（毫秒），超过此值才会拼接完整 SQL 到日志。
     * 设为 -1 则每次都打印（调试用），设为很大值（如 1000）则只关注慢 SQL。
     * 根据实际场景调整：开发环境可设 -1，生产环境推荐 200～500。
     */
    private static final long SLOW_THRESHOLD_MS = 200;

    @Override
    public Object intercept(Invocation invocation) throws Throwable {
        // 计时
        StopWatch stopWatch = new StopWatch();
        stopWatch.start();
        Object proceed = invocation.proceed();
        stopWatch.stop();
        long costTime = stopWatch.getTotalTimeMillis();

        MappedStatement mappedStatement = (MappedStatement) invocation.getArgs()[0];
        String mapperMethod = mappedStatement.getId();
        // 未超过慢查询阈值时不拼接 SQL，减少高频场景的性能损耗
        if (costTime < SLOW_THRESHOLD_MS) {
            return proceed;
        }

        String printSql = null;
        try {
            printSql = generateSql(invocation);
        } catch (Exception e) {
            log.error("生成SQL日志异常", e);
        }

        if (printSql != null) {
            log.warn("⚠️⚠️⚠️ SQL执行耗时超过 {}ms， cost={}ms | method={} | sql={}", SLOW_THRESHOLD_MS, costTime, mapperMethod, printSql);
        } else {
            log.warn("⚠️⚠️⚠️ SQL执行耗时超过 {}ms， cost={}ms | method={} | sql=【生成失败，参见上文错误日志】", SLOW_THRESHOLD_MS, costTime, mapperMethod);
        }
        return proceed;
    }

    private static String generateSql(Invocation invocation) {
        MappedStatement mappedStatement = (MappedStatement) invocation.getArgs()[0];
        Object parameter = invocation.getArgs().length > 1 ? invocation.getArgs()[1] : null;

        Configuration configuration = mappedStatement.getConfiguration();
        BoundSql boundSql = mappedStatement.getBoundSql(parameter);

        // 原始 SQL 中的多余空白压缩为一个空格
        String sql = boundSql.getSql().replaceAll("[\\s]+", " ");
        Object parameterObject = boundSql.getParameterObject();
        List<ParameterMapping> parameterMappings = boundSql.getParameterMappings();

        // 没有参数，直接返回
        if (parameterObject == null || parameterMappings == null || parameterMappings.isEmpty()) {
            return sql;
        }

        TypeHandlerRegistry typeHandlerRegistry = configuration.getTypeHandlerRegistry();

        if (typeHandlerRegistry.hasTypeHandler(parameterObject.getClass())) {
            // 简单类型参数：只占一个 ?，直接替换
            sql = sql.replaceFirst("\\?", Matcher.quoteReplacement(getParameterValue(parameterObject)));
        } else {
            // 【优化】用 StringBuilder 顺序遍历，避免参数值含 ? 导致错位
            StringBuilder builder = new StringBuilder();
            String sqlPart = sql;

            for (ParameterMapping param : parameterMappings) {
                String propertyName = param.getProperty();
                // 找到第一个 ? 的位置，截取之前的部分 + 参数值
                int idx = sqlPart.indexOf('?');
                if (idx < 0) {
                    builder.append(sqlPart);
                    break;
                }
                builder.append(sqlPart, 0, idx);

                MetaObject metaObject = configuration.newMetaObject(parameterObject);
                String paramValue;
                if (metaObject.hasGetter(propertyName)) {
                    Object obj = metaObject.getValue(propertyName);
                    paramValue = getParameterValue(obj);
                } else if (boundSql.hasAdditionalParameter(propertyName)) {
                    Object obj = boundSql.getAdditionalParameter(propertyName);
                    paramValue = getParameterValue(obj);
                } else {
                    paramValue = "【缺失:" + propertyName + "】";
                }
                builder.append(paramValue);
                sqlPart = sqlPart.substring(idx + 1);
            }
            // 追加剩余部分（最后一个 ? 之后的内容）
            builder.append(sqlPart);
            sql = builder.toString();
        }
        return sql;
    }

    private static String getParameterValue(Object obj) {
        if (obj == null) {
            return "null";
        }
        if (obj instanceof String) {
            // 【优化】转义单引号，防止日志 SQL 被截断
            return "'" + ((String) obj).replace("'", "''") + "'";
        } else if (obj instanceof Date) {
            DateFormat format = DateFormat.getDateTimeInstance(DateFormat.DEFAULT, DateFormat.DEFAULT, Locale.CHINA);
            return "'" + format.format((Date) obj) + "'";
        }
        return obj.toString();
    }
}
