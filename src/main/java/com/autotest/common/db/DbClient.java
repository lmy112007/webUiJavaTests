package com.autotest.common.db;

import com.autotest.common.config.Settings;
import com.autotest.common.runtime.LogText;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import lombok.extern.slf4j.Slf4j;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 从套件级连接池取一条连接。业务 SQL 用 :名字 占位。
 */
@Slf4j
public final class DbClient implements AutoCloseable {
    private static final Pattern NAMED = Pattern.compile(":([A-Za-z0-9_]+)");
    private static HikariDataSource pool;
    private static String lastSql = "";

    private final Connection connection;

    /** 持有从连接池取出的一条连接。 */
    private DbClient(Connection connection) {
        this.connection = connection;
    }

    /** 取出一条连接。用 try-with-resources 关闭，连接会还回池。 */
    public static DbClient open() {
        return new DbClient(dataSource().connection());
    }

    /** 最近一次查询或执行的 SQL，失败报告会附上它。 */
    public static String lastSql() {
        return lastSql;
    }

    /** 套件结束时关闭连接池。用例里不要调用。 */
    public static synchronized void closePool() {
        if (pool != null) {
            pool.close();
            pool = null;
            log.info("数据库连接池已关闭");
        }
    }

    /** 查一行。没有记录返回 null。占位写 :名字，Map 的键不要带冒号。 */
    public Map<String, Object> fetchOne(String sql, Map<String, Object> params) {
        Bound bound = bind(sql, params);
        lastSql = bound.sql + " " + bound.args;
        log.info("查询 SQL={} 参数={}", bound.sql, bound.args);
        try (PreparedStatement statement = connection.prepareStatement(bound.sql)) {
            bindArgs(statement, bound.args);
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) {
                    log.info("查询结果: 无记录");
                    return null;
                }
                Map<String, Object> row = readRow(rows);
                log.info("查询结果: {}", row);
                return row;
            }
        } catch (SQLException ex) {
            log.error("查询失败 SQL={} 原因={}", bound.sql, LogText.brief(ex));
            log.debug("查询失败详情", ex);
            throw new IllegalStateException("查询失败 " + bound.sql, ex);
        }
    }

    /** 执行插入、更新或删除，返回影响行数。占位写法与 fetchOne 相同。 */
    public int execute(String sql, Map<String, Object> params) {
        Bound bound = bind(sql, params);
        lastSql = bound.sql + " " + bound.args;
        log.info("执行 SQL={} 参数={}", bound.sql, bound.args);
        try (PreparedStatement statement = connection.prepareStatement(bound.sql)) {
            bindArgs(statement, bound.args);
            int affected = statement.executeUpdate();
            log.info("影响行数={}", affected);
            return affected;
        } catch (SQLException ex) {
            log.error("执行失败 SQL={} 原因={}", bound.sql, LogText.brief(ex));
            log.debug("执行失败详情", ex);
            throw new IllegalStateException("执行失败 " + bound.sql, ex);
        }
    }

    /** 把连接还回池。关闭失败只记警告。 */
    @Override
    public void close() {
        try {
            connection.close();
        } catch (SQLException ex) {
            log.warn("归还连接失败 原因={}", ex.getMessage());
        }
    }

    /** 第一次使用时创建连接池，之后复用。 */
    private static synchronized DataSourceHolder dataSource() {
        if (pool == null || pool.isClosed()) {
            Settings settings = Settings.get();
            settings.requireDatabase();
            int poolSize = settings.dbNumber("pool", settings.dbPoolSize(), 5);
            int maxOverflow = settings.dbNumber("overflow", settings.dbMaxOverflow(), 10);
            int poolTimeout = settings.dbNumber("poolTimeout", settings.dbPoolTimeout(), 30);
            int poolRecycle = settings.dbNumber("recycle", settings.dbPoolRecycle(), 3600);
            int connectTimeout = settings.dbNumber("connect", settings.dbConnectTimeout(), 10);
            int readTimeout = settings.dbNumber("read", settings.dbReadTimeout(), 30);
            HikariConfig config = new HikariConfig();
            config.setJdbcUrl("jdbc:mysql://" + settings.dbHost() + ":" + settings.dbPort() + "/"
                    + settings.dbName() + "?useSSL=false&characterEncoding=utf8&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true");
            config.setUsername(settings.dbUser());
            config.setPassword(settings.dbPassword());
            config.setMinimumIdle(poolSize);
            config.setMaximumPoolSize(poolSize + maxOverflow);
            config.setConnectionTimeout(poolTimeout * 1000L);
            config.setMaxLifetime(poolRecycle * 1000L);
            config.addDataSourceProperty("connectTimeout", connectTimeout * 1000);
            config.addDataSourceProperty("socketTimeout", readTimeout * 1000);
            log.info("连接数据库 host={} port={} db={} user={}", settings.dbHost(), settings.dbPort(), settings.dbName(), settings.dbUser());
            pool = new HikariDataSource(config);
        }
        return new DataSourceHolder(pool);
    }

    /** 把 :名字 换成 ?，并按出现顺序收集参数。缺键时抛异常。 */
    private static Bound bind(String sql, Map<String, Object> params) {
        Matcher matcher = NAMED.matcher(sql);
        StringBuilder parsed = new StringBuilder();
        List<Object> args = new ArrayList<>();
        while (matcher.find()) {
            String key = matcher.group(1);
            if (params == null || !params.containsKey(key)) {
                throw new IllegalArgumentException("SQL 缺少参数 " + key);
            }
            args.add(params.get(key));
            matcher.appendReplacement(parsed, "?");
        }
        matcher.appendTail(parsed);
        return new Bound(parsed.toString(), args);
    }

    /** 按顺序把参数填进 PreparedStatement，下标从 1 开始。 */
    private static void bindArgs(PreparedStatement statement, List<Object> args) throws SQLException {
        for (int i = 0; i < args.size(); i++) {
            statement.setObject(i + 1, args.get(i));
        }
    }

    /** 把当前行读成列名到值的 Map。 */
    private static Map<String, Object> readRow(ResultSet rows) throws SQLException {
        ResultSetMetaData meta = rows.getMetaData();
        Map<String, Object> row = new LinkedHashMap<>();
        for (int i = 1; i <= meta.getColumnCount(); i++) {
            String label = meta.getColumnLabel(i);
            row.put(label, rows.getObject(i));
        }
        return row;
    }

    /** 已经把命名参数换成问号后的 SQL 和参数列表。 */
    private record Bound(String sql, List<Object> args) {
    }

    /** 连接池的包装。connection 从池里取一条连接。 */
    private record DataSourceHolder(HikariDataSource source) {
        /** 从池里取一条连接。失败时抛出带数据库原因的异常。 */
        Connection connection() {
            try {
                return source.getConnection();
            } catch (SQLException ex) {
                log.error("获取数据库连接失败 原因={}", LogText.brief(ex));
                log.debug("获取数据库连接失败详情", ex);
                throw new IllegalStateException("获取数据库连接失败", ex);
            }
        }
    }
}
