package com.autotest.job;

import com.autotest.common.config.Settings;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Jenkins 入口。拉取代码、跑 TestNG、生成 Allure HTML、上传并发送钉钉。
 * 直接执行 mvn test 不会进入这里，因此不会发钉钉。
 */
@Slf4j
public final class RunJob {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final int FAIL_LIMIT = 20;
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyy/MM/dd");
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    /** 禁止从外部 new。 */
    private RunJob() {
    }

    /**
     * 在项目根目录运行。GIT_PULL、TEST_GROUPS、HEADLESS 只在这里读取。
     * mvn test 不经过这里，也不会发钉钉。
     */
    public static void main(String[] args) {
        Settings settings = Settings.get();
        Path root = Settings.root();
        log.info("开始执行 目录={}", root);
        if (!pull(root, settings)) {
            System.exit(1);
        }
        Path lock = root.resolve(".run.lock");
        if (!acquire(lock)) {
            System.exit(1);
        }
        int testCode = 1;
        try {
            clearResults(root.resolve("target").resolve("allure-results"));
            testCode = mvnTest(root);
            log.info("用例结束 退出码={}", testCode);
            LocalDateTime now = LocalDateTime.now();
            String relative = now.format(DAY) + "/web-ui-java-" + now.format(STAMP);
            Path folder = reportRoot(settings).resolve(relative);
            Files.createDirectories(folder.getParent());
            boolean generated = generate(root.resolve("target").resolve("allure-results"), folder);
            boolean uploaded = generated && upload(settings, folder, relative);
            Summary summary = summarize(root.resolve("target").resolve("allure-results"));
            log.info("本次结果 总数={} 通过={} 不通过={} 跳过={}", summary.total(), summary.passed, summary.failed, summary.skipped);
            notify(settings, message(settings, summary, reportLine(settings, relative, generated, uploaded)));
        } catch (Exception ex) {
            log.error("执行中断 原因={}", ex.getMessage());
            testCode = 1;
        } finally {
            release(lock);
        }
        System.exit(testCode);
    }

    /** GIT_PULL 为 true 或 1 时执行 git pull --ff-only。失败则发钉钉并停止。 */
    private static boolean pull(Path root, Settings settings) {
        if (!truthy(System.getenv("GIT_PULL"))) {
            log.info("本次不拉取代码");
            return true;
        }
        log.info("开始拉取代码");
        int code = run(root, List.of("git", "-C", root.toString(), "pull", "--ff-only"), false);
        if (code != 0) {
            log.error("拉取代码失败 退出码={}", code);
            notify(settings, "Java 界面自动化\n拉取代码失败，本次未跑用例");
            return false;
        }
        log.info("拉取代码完成");
        return true;
    }

    /** 执行 mvn test。TEST_GROUPS 非空时只跑该分组。返回 Maven 退出码。 */
    private static int mvnTest(Path root) {
        List<String> command = new ArrayList<>();
        command.add("mvn");
        command.add("test");
        String groups = System.getenv("TEST_GROUPS");
        if (groups != null && !groups.isBlank()) {
            command.add("-Dgroups=" + groups.trim());
        }
        log.info("开始执行用例");
        return run(root, command, true);
    }

    /** 用 allure 命令把结果生成 HTML。命令不存在或没有 index.html 时返回 false。 */
    private static boolean generate(Path results, Path folder) {
        int code = run(folder.getParent(), List.of("allure", "generate", results.toString(), "-o", folder.toString(), "--clean"), false);
        if (code != 0) {
            log.error("未找到 allure 命令或报告未生成 退出码={}", code);
            return false;
        }
        return Files.isRegularFile(folder.resolve("index.html"));
    }

    /** REPORT_PLACE=aliyun 时用 scp 上传报告。缺 SSH 配置时返回 false。 */
    private static boolean upload(Settings settings, Path folder, String relative) {
        if (!"aliyun".equalsIgnoreCase(settings.reportPlace())) {
            return false;
        }
        String host = settings.reportSshHost();
        String remoteRoot = settings.reportRemoteDir();
        String key = expandHome(settings.reportSshKey());
        if (host.isBlank() || remoteRoot.isBlank() || key.isBlank()) {
            log.error("报告未上传 缺少 SSH 配置");
            return false;
        }
        String user = settings.reportSshUser().isBlank() ? "root" : settings.reportSshUser();
        String port = settings.reportSshPort().isBlank() ? "22" : settings.reportSshPort();
        String remoteParent = remoteRoot.replaceAll("/$", "") + "/" + relative.substring(0, relative.lastIndexOf('/'));
        int mkdir = run(folder.getParent(), List.of(
                "ssh", "-i", key, "-p", port, "-o", "StrictHostKeyChecking=accept-new",
                user + "@" + host, "mkdir", "-p", remoteParent), false);
        if (mkdir != 0) {
            log.error("报告未上传 目录={}", remoteParent);
            return false;
        }
        int copy = run(folder.getParent(), List.of(
                "scp", "-i", key, "-P", port, "-o", "StrictHostKeyChecking=accept-new",
                "-r", folder.toString(), user + "@" + host + ":" + remoteParent + "/"), false);
        if (copy != 0) {
            log.error("报告未上传 目录={}", remoteParent);
            return false;
        }
        log.info("报告已上传 目录={}/{}", remoteParent, folder.getFileName());
        return true;
    }

    /** 钉钉里的报告一行：未生成、未上传，或完整链接。 */
    private static String reportLine(Settings settings, String relative, boolean generated, boolean uploaded) {
        if (!generated) {
            return "报告未生成";
        }
        String place = settings.reportPlace().isBlank() ? "local" : settings.reportPlace().toLowerCase();
        if ("aliyun".equals(place) && !uploaded) {
            return "报告未上传";
        }
        String base = "aliyun".equals(place) ? settings.reportAliyunUrl() : settings.reportLocalUrl();
        if (base.isBlank()) {
            base = "http://" + lanIp();
        }
        return base.replaceAll("/$", "") + "/" + relative + "/";
    }

    /** 报告根目录。未配置 REPORT_DIR 时用项目下的 reports。 */
    private static Path reportRoot(Settings settings) {
        if (settings.reportDir().isBlank()) {
            return Settings.root().resolve("reports");
        }
        return Path.of(settings.reportDir());
    }

    /** 统计 allure-results 里的通过、失败和跳过。 */
    private static Summary summarize(Path results) throws IOException {
        Summary summary = new Summary();
        if (!Files.isDirectory(results)) {
            return summary;
        }
        try (Stream<Path> files = Files.list(results)) {
            for (Path file : files.filter(path -> path.getFileName().toString().endsWith("-result.json")).toList()) {
                JsonNode node = JSON.readTree(file.toFile());
                String status = node.path("status").asText("");
                switch (status) {
                    case "passed" -> summary.passed++;
                    case "skipped" -> summary.skipped++;
                    case "failed", "broken" -> {
                        summary.failed++;
                        summary.rows.add(failed(node));
                    }
                    default -> {
                    }
                }
            }
        }
        summary.rows.sort(Comparator.comparing(FailedCase::title));
        return summary;
    }

    /** 从一条失败结果里取出用例名、第一个失败步骤和原因的第一行。 */
    private static FailedCase failed(JsonNode node) {
        String step = "";
        for (JsonNode item : node.path("steps")) {
            String status = item.path("status").asText("");
            if ("failed".equals(status) || "broken".equals(status)) {
                step = item.path("name").asText("");
                break;
            }
        }
        String reason = node.path("statusDetails").path("message").asText("");
        int line = reason.indexOf('\n');
        if (line > 0) {
            reason = reason.substring(0, line);
        }
        return new FailedCase(node.path("name").asText("未命名用例"), step, reason);
    }

    /** 拼钉钉正文。失败用例最多列 20 条。 */
    private static String message(Settings settings, Summary summary, String reportLine) {
        List<String> lines = new ArrayList<>();
        lines.add("Java 界面自动化");
        lines.add("环境 " + settings.appEnv() + " / chrome / " + settings.viewportWidth() + "x" + settings.viewportHeight());
        lines.add("总数 " + summary.total());
        lines.add("通过 " + summary.passed);
        lines.add("不通过 " + summary.failed);
        lines.add("跳过 " + summary.skipped);
        lines.add("报告 " + reportLine);
        if (summary.rows.isEmpty()) {
            return String.join("\n", lines);
        }
        lines.add("");
        lines.add("不通过用例：");
        int shown = Math.min(FAIL_LIMIT, summary.rows.size());
        for (int i = 0; i < shown; i++) {
            FailedCase row = summary.rows.get(i);
            lines.add((i + 1) + ". " + row.title);
            if (!row.step.isBlank()) {
                lines.add("   步骤：" + row.step);
            }
            if (!row.reason.isBlank()) {
                lines.add("   原因：" + row.reason);
            }
        }
        if (summary.rows.size() > FAIL_LIMIT) {
            lines.add("其余见报告");
        }
        return String.join("\n", lines);
    }

    /** 发送钉钉文本。未配置 webhook 时跳过。 */
    private static void notify(Settings settings, String text) {
        String webhook = dingtalkUrl(settings);
        if (webhook.isBlank()) {
            log.info("未配置钉钉，跳过通知");
            return;
        }
        log.info("开始发送钉钉");
        try {
            HttpURLConnection connection = (HttpURLConnection) URI.create(webhook).toURL().openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(15000);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json");
            byte[] body = JSON.writeValueAsBytes(JSON.createObjectNode()
                    .put("msgtype", "text")
                    .set("text", JSON.createObjectNode().put("content", text)));
            connection.getOutputStream().write(body);
            String payload = new String(connection.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            JsonNode data = JSON.readTree(payload);
            if (data.path("errcode").asInt(0) != 0) {
                log.error("钉钉发送失败 原因={}", data.path("errmsg").asText(data.path("errcode").asText()));
                return;
            }
            log.info("钉钉已发送");
        } catch (Exception ex) {
            log.error("钉钉发送失败");
        }
    }

    /** 有加签密钥时在 webhook 上附上 timestamp 和 sign。 */
    private static String dingtalkUrl(Settings settings) {
        String webhook = settings.dingtalkWebhook();
        String secret = settings.dingtalkSecret();
        if (webhook.isBlank() || secret.isBlank()) {
            return webhook;
        }
        try {
            String timestamp = String.valueOf(System.currentTimeMillis());
            String signText = timestamp + "\n" + secret;
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String sign = URLEncoder.encode(Base64.getEncoder().encodeToString(mac.doFinal(signText.getBytes(StandardCharsets.UTF_8))), StandardCharsets.UTF_8);
            String join = webhook.contains("?") ? "&" : "?";
            return webhook + join + "timestamp=" + timestamp + "&sign=" + sign;
        } catch (Exception ex) {
            log.error("钉钉签名失败");
            return "";
        }
    }

    /** 在 Windows 上用 cmd /c 执行命令。inherit 为 true 时输出直接打到控制台。 */
    private static int run(Path directory, List<String> command, boolean inherit) {
        try {
            List<String> windows = new ArrayList<>();
            windows.add("cmd");
            windows.add("/c");
            windows.addAll(command);
            ProcessBuilder builder = new ProcessBuilder(windows);
            if (directory != null) {
                builder.directory(directory.toFile());
            }
            if (inherit) {
                builder.inheritIO();
            } else {
                builder.redirectErrorStream(true);
            }
            Process process = builder.start();
            if (!inherit) {
                process.getInputStream().readAllBytes();
            }
            return process.waitFor();
        } catch (Exception ex) {
            log.error("命令失败 {} 原因={}", command, ex.getMessage());
            return 1;
        }
    }

    /** 删掉上次的 allure-results，避免新旧结果混在一起。 */
    private static void clearResults(Path results) throws IOException {
        if (!Files.exists(results)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(results)) {
            walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException ex) {
                    throw new IllegalStateException(ex);
                }
            });
        }
    }

    /** 写锁文件防止同时跑两份。锁里的进程还在时返回 false。 */
    private static boolean acquire(Path lock) {
        try {
            if (Files.exists(lock)) {
                String text = Files.readString(lock).trim();
                long pid = Long.parseLong(text);
                if (ProcessHandle.of(pid).isPresent()) {
                    log.error("已有任务在执行 pid={}", pid);
                    return false;
                }
            }
            Files.writeString(lock, String.valueOf(ProcessHandle.current().pid()));
            return true;
        } catch (Exception ex) {
            log.error("无法锁定本次执行 原因={}", ex.getMessage());
            return false;
        }
    }

    /** 删除锁文件。删不掉只记警告。 */
    private static void release(Path lock) {
        try {
            Files.deleteIfExists(lock);
        } catch (IOException ex) {
            log.warn("锁文件未删除 原因={}", ex.getMessage());
        }
    }

    /** true 或 1 视为打开，其他值视为关闭。 */
    private static boolean truthy(String value) {
        return value != null && (value.equalsIgnoreCase("true") || value.equals("1"));
    }

    /** 把路径开头的 ~ 换成用户主目录。 */
    private static String expandHome(String path) {
        if (path.startsWith("~")) {
            return System.getProperty("user.home") + path.substring(1);
        }
        return path;
    }

    /** 本机地址。取不到时用 127.0.0.1，供报告链接兜底。 */
    private static String lanIp() {
        try {
            return InetAddress.getLocalHost().getHostAddress();
        } catch (Exception ex) {
            return "127.0.0.1";
        }
    }

    private static final class Summary {
        private int passed;
        private int failed;
        private int skipped;
        private final List<FailedCase> rows = new ArrayList<>();

        /** 通过、失败、跳过的合计。 */
        private int total() {
            return passed + failed + skipped;
        }
    }

    /** 一条失败用例：标题、失败步骤、原因第一行。 */
    private record FailedCase(String title, String step, String reason) {
    }
}
