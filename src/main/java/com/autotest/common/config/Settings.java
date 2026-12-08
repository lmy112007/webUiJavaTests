package com.autotest.common.config;

import io.github.cdimascio.dotenv.Dotenv;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 读取项目根目录的 .env。系统环境变量覆盖同名项。
 * 浏览器、日志和视口在启动时检查。数据库项可以留空。
 */
public final class Settings {

    private static Settings current;

    private final String appEnv;
    private final boolean headless;
    private final String browser;
    private final String tlsMax;
    private final String logLevel;
    private final int viewportWidth;
    private final int viewportHeight;
    private final int overflowTolerance;
    private final int layoutLimit;
    private final int noteLimit;
    private final String dbHost;
    private final Integer dbPort;
    private final String dbUser;
    private final String dbPassword;
    private final String dbName;
    private final Integer dbPoolSize;
    private final Integer dbMaxOverflow;
    private final Integer dbPoolTimeout;
    private final Integer dbPoolRecycle;
    private final Integer dbConnectTimeout;
    private final Integer dbReadTimeout;
    private final Integer dbWriteTimeout;
    private final String reportPlace;
    private final String reportDir;
    private final String reportLocalUrl;
    private final String reportAliyunUrl;
    private final String reportSshHost;
    private final String reportSshUser;
    private final String reportSshPort;
    private final String reportSshKey;
    private final String reportRemoteDir;
    private final String dingtalkWebhook;
    private final String dingtalkSecret;

    /** 从 .env 读入全部配置。必填项为空时在这里抛异常。 */
    private Settings(Dotenv dotenv) {
        appEnv = required(dotenv, "APP_ENV");
        headless = Boolean.parseBoolean(required(dotenv, "HEADLESS"));
        browser = required(dotenv, "BROWSER");
        tlsMax = optional(dotenv, "TLS_MAX");
        logLevel = required(dotenv, "LOG_LEVEL");
        viewportWidth = integer(dotenv, "VIEWPORT_WIDTH", true);
        viewportHeight = integer(dotenv, "VIEWPORT_HEIGHT", true);
        overflowTolerance = integer(dotenv, "OVERFLOW_TOLERANCE", true);
        layoutLimit = integer(dotenv, "LAYOUT_LIMIT", true);
        noteLimit = integer(dotenv, "NOTE_LIMIT", true);
        dbHost = optional(dotenv, "DB_HOST");
        dbPort = blankToNull(optional(dotenv, "DB_PORT")) == null ? null : integer(dotenv, "DB_PORT", false);
        dbUser = optional(dotenv, "DB_USER");
        dbPassword = optional(dotenv, "DB_PASSWORD");
        dbName = optional(dotenv, "DB_NAME");
        dbPoolSize = optionalInt(dotenv, "DB_POOL_SIZE");
        dbMaxOverflow = optionalInt(dotenv, "DB_MAX_OVERFLOW");
        dbPoolTimeout = optionalInt(dotenv, "DB_POOL_TIMEOUT");
        dbPoolRecycle = optionalInt(dotenv, "DB_POOL_RECYCLE");
        dbConnectTimeout = optionalInt(dotenv, "DB_CONNECT_TIMEOUT");
        dbReadTimeout = optionalInt(dotenv, "DB_READ_TIMEOUT");
        dbWriteTimeout = optionalInt(dotenv, "DB_WRITE_TIMEOUT");
        reportPlace = optional(dotenv, "REPORT_PLACE");
        reportDir = optional(dotenv, "REPORT_DIR");
        reportLocalUrl = optional(dotenv, "REPORT_LOCAL_URL");
        reportAliyunUrl = optional(dotenv, "REPORT_ALIYUN_URL");
        reportSshHost = optional(dotenv, "REPORT_SSH_HOST");
        reportSshUser = optional(dotenv, "REPORT_SSH_USER");
        reportSshPort = optional(dotenv, "REPORT_SSH_PORT");
        reportSshKey = optional(dotenv, "REPORT_SSH_KEY");
        reportRemoteDir = optional(dotenv, "REPORT_REMOTE_DIR");
        dingtalkWebhook = optional(dotenv, "DINGTALK_WEBHOOK");
        dingtalkSecret = optional(dotenv, "DINGTALK_SECRET");
    }

    /** 取已加载的配置。第一次调用时读取 .env。 */
    public static synchronized Settings get() {
        if (current == null) {
            current = load();
        }
        return current;
    }

    /** 项目根目录，即启动时的工作目录。 */
    public static Path root() {
        return Path.of(System.getProperty("user.dir")).toAbsolutePath().normalize();
    }

    /** 读取 .env，并把 LOG_LEVEL 交给日志。文件缺失时仍继续，缺必填项才失败。 */
    private static Settings load() {
        Dotenv dotenv = Dotenv.configure()
                .directory(root().toString())
                .ignoreIfMalformed()
                .ignoreIfMissing()
                .load();
        Settings settings = new Settings(dotenv);
        System.setProperty("LOG_LEVEL", settings.logLevel);
        return settings;
    }

    /** 同名系统环境变量优先于 .env。 */
    private static String value(Dotenv dotenv, String key) {
        String fromEnv = System.getenv(key);
        if (fromEnv != null && !fromEnv.isBlank()) {
            return fromEnv.trim();
        }
        String fromFile = dotenv.get(key);
        return fromFile == null ? "" : fromFile.trim();
    }

    /** 读取必填项。为空时抛异常。 */
    private static String required(Dotenv dotenv, String key) {
        String value = value(dotenv, key);
        if (value.isBlank()) {
            throw new IllegalStateException("启动前缺少配置：" + key);
        }
        return value;
    }

    /** 读取可选项。未配置时返回空字符串。 */
    private static String optional(Dotenv dotenv, String key) {
        return value(dotenv, key);
    }

    /** 空白视为未配置。 */
    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    /** 把配置读成整数。不是整数时抛异常。 */
    private static int integer(Dotenv dotenv, String key, boolean required) {
        String raw = required ? required(dotenv, key) : optional(dotenv, key);
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException ex) {
            throw new IllegalStateException(key + " 必须是整数，实际=" + raw);
        }
    }

    /** 可选整数。未配置时返回 null，由调用方用默认值。 */
    private static Integer optionalInt(Dotenv dotenv, String key) {
        String raw = optional(dotenv, key);
        if (raw.isBlank()) {
            return null;
        }
        return integer(dotenv, key, false);
    }

    /** 打开数据库前调用。缺 DB_HOST、DB_PORT、DB_USER、DB_NAME 时抛异常。 */
    public void requireDatabase() {
        List<String> missing = new ArrayList<>();
        if (dbHost.isBlank()) {
            missing.add("DB_HOST");
        }
        if (dbPort == null) {
            missing.add("DB_PORT");
        }
        if (dbUser.isBlank()) {
            missing.add("DB_USER");
        }
        if (dbName.isBlank()) {
            missing.add("DB_NAME");
        }
        if (!missing.isEmpty()) {
            throw new IllegalStateException("连接数据库前缺少配置：" + String.join("、", missing));
        }
    }

    /** 数据库数值配置。未填写时用 fallback。name 只用于调用处区分含义。 */
    public int dbNumber(String name, Integer value, int fallback) {
        return value == null ? fallback : value;
    }

    /** 读取 APP_ENV，写入钉钉正文里的环境名。 */
    public String appEnv() {
        return appEnv;
    }

    /** 读取 HEADLESS。true 时浏览器无界面。 */
    public boolean headless() {
        return headless;
    }

    /** 读取 BROWSER。只接受 chrome 或 chromium。 */
    public String browser() {
        return browser;
    }

    /** 读取 TLS_MAX。等于 1.2 时浏览器只使用 TLS 1.2。 */
    public String tlsMax() {
        return tlsMax;
    }

    /** 读取 LOG_LEVEL，决定日志文件的详细程度。 */
    public String logLevel() {
        return logLevel;
    }

    /** 读取 VIEWPORT_WIDTH，单位像素。 */
    public int viewportWidth() {
        return viewportWidth;
    }

    /** 读取 VIEWPORT_HEIGHT，单位像素。 */
    public int viewportHeight() {
        return viewportHeight;
    }

    /** 读取 OVERFLOW_TOLERANCE。横向溢出超过该像素数才记为问题。 */
    public int overflowTolerance() {
        return overflowTolerance;
    }

    /** 读取 LAYOUT_LIMIT。页面巡检最多保留多少条布局问题。 */
    public int layoutLimit() {
        return layoutLimit;
    }

    /** 读取 NOTE_LIMIT。写入报告的巡检记录最多多少条。 */
    public int noteLimit() {
        return noteLimit;
    }

    /** 读取 DB_HOST。界面用例可以留空。 */
    public String dbHost() {
        return dbHost;
    }

    /** 读取 DB_PORT。未配置时为 null。 */
    public Integer dbPort() {
        return dbPort;
    }

    /** 读取 DB_USER。 */
    public String dbUser() {
        return dbUser;
    }

    /** 读取 DB_PASSWORD。不会写入日志。 */
    public String dbPassword() {
        return dbPassword;
    }

    /** 读取 DB_NAME。 */
    public String dbName() {
        return dbName;
    }

    /** 读取 DB_POOL_SIZE。未配置时连接池用默认值。 */
    public Integer dbPoolSize() {
        return dbPoolSize;
    }

    /** 读取 DB_MAX_OVERFLOW。连接池允许超出的连接数。 */
    public Integer dbMaxOverflow() {
        return dbMaxOverflow;
    }

    /** 读取 DB_POOL_TIMEOUT，单位秒。等待连接的最长时间。 */
    public Integer dbPoolTimeout() {
        return dbPoolTimeout;
    }

    /** 读取 DB_POOL_RECYCLE，单位秒。连接的最长存活时间。 */
    public Integer dbPoolRecycle() {
        return dbPoolRecycle;
    }

    /** 读取 DB_CONNECT_TIMEOUT，单位秒。 */
    public Integer dbConnectTimeout() {
        return dbConnectTimeout;
    }

    /** 读取 DB_READ_TIMEOUT，单位秒。 */
    public Integer dbReadTimeout() {
        return dbReadTimeout;
    }

    /** 读取 DB_WRITE_TIMEOUT，单位秒。当前连接池未使用该项。 */
    public Integer dbWriteTimeout() {
        return dbWriteTimeout;
    }

    /** 读取 REPORT_PLACE。aliyun 时上传报告，其他值只留在本机。 */
    public String reportPlace() {
        return reportPlace;
    }

    /** 读取 REPORT_DIR。HTML 报告的本机根目录。 */
    public String reportDir() {
        return reportDir;
    }

    /** 读取 REPORT_LOCAL_URL。钉钉里本机报告的链接前缀。 */
    public String reportLocalUrl() {
        return reportLocalUrl;
    }

    /** 读取 REPORT_ALIYUN_URL。钉钉里已上传报告的链接前缀。 */
    public String reportAliyunUrl() {
        return reportAliyunUrl;
    }

    /** 读取 REPORT_SSH_HOST。上传报告的服务器地址。 */
    public String reportSshHost() {
        return reportSshHost;
    }

    /** 读取 REPORT_SSH_USER。为空时按 root 上传。 */
    public String reportSshUser() {
        return reportSshUser;
    }

    /** 读取 REPORT_SSH_PORT。为空时用 22。 */
    public String reportSshPort() {
        return reportSshPort;
    }

    /** 读取 REPORT_SSH_KEY。私钥路径，可用 ~ 表示用户目录。 */
    public String reportSshKey() {
        return reportSshKey;
    }

    /** 读取 REPORT_REMOTE_DIR。服务器上的报告根目录。 */
    public String reportRemoteDir() {
        return reportRemoteDir;
    }

    /** 读取 DINGTALK_WEBHOOK。为空则不发钉钉。 */
    public String dingtalkWebhook() {
        return dingtalkWebhook;
    }

    /** 读取 DINGTALK_SECRET。机器人开了加签才需要。 */
    public String dingtalkSecret() {
        return dingtalkSecret;
    }
}
