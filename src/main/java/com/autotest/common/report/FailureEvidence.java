package com.autotest.common.report;

import com.autotest.common.db.DbClient;
import com.autotest.common.driver.DriverHolder;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.qameta.allure.Allure;
import io.qameta.allure.AllureLifecycle;
import io.qameta.allure.model.Status;
import io.qameta.allure.model.StatusDetails;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;
import org.testng.ITestResult;
import lombok.extern.slf4j.Slf4j;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 把失败截图、页面地址、源码、最后一次 SQL 写回对应用例。
 * Allure 在 @AfterMethod 之前已经把用例结果落盘，所以按用例编号改结果文件。
 * 由基类调用，用例里不必自己调用。
 */
@Slf4j
public final class FailureEvidence {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String CASE_ID = "ALLURE_UUID";

    /** 禁止从外部 new。 */
    private FailureEvidence() {
    }

    /** 把当前页地址、截图、源码和最后一次 SQL 写回这条用例。没有浏览器时只写 SQL。 */
    public static void attach(ITestResult result) {
        write(result, capture());
    }

    /** 把一段文本写回这条用例，例如页面巡检记录。 */
    static void attachText(ITestResult result, String name, String text) {
        write(result, List.of(textPiece(name, "text/plain", ".txt", text)));
    }

    /**
     * 用例方法已经通过、收尾时才失败（例如页面巡检）时，把报告里的这条用例改成失败。
     * 已经是失败或中断的用例保持原状态。
     */
    public static void markFailed(ITestResult result, Throwable failure) {
        String uuid = caseId(result);
        if (uuid == null) {
            return;
        }
        String message = failure.getMessage() == null ? failure.toString() : failure.getMessage();
        AllureLifecycle lifecycle = Allure.getLifecycle();
        if (lifecycle.setCurrentTestCase(uuid)) {
            lifecycle.updateTestCase(uuid, test -> {
                if (test.getStatus() == null || test.getStatus() == Status.PASSED) {
                    test.setStatus(Status.FAILED);
                    test.setStatusDetails(new StatusDetails().setMessage(message));
                }
            });
            lifecycle.writeTestCase(uuid);
            return;
        }
        try {
            Path resultFile = resultsDir().resolve(uuid + "-result.json");
            if (!Files.isRegularFile(resultFile)) {
                log.warn("用例结果文件不存在，失败状态未写入报告 文件={}", resultFile.getFileName());
                return;
            }
            JsonNode root = JSON.readTree(resultFile.toFile());
            if (!(root instanceof ObjectNode object) || !"passed".equals(root.path("status").asText())) {
                return;
            }
            object.put("status", "failed");
            ObjectNode details = object.putObject("statusDetails");
            details.put("known", false);
            details.put("muted", false);
            details.put("flaky", false);
            details.put("message", message);
            JSON.writeValue(resultFile.toFile(), object);
        } catch (Exception ex) {
            log.warn("失败状态未写入报告 原因={}", ex.getMessage());
        }
    }

    /** 采集当前能拿到的地址、截图、源码和 SQL。某一项失败只记一行原因。 */
    private static List<Piece> capture() {
        List<Piece> pieces = new ArrayList<>();
        WebDriver driver;
        try {
            driver = DriverHolder.get();
        } catch (IllegalStateException ex) {
            addSql(pieces);
            return pieces;
        }
        try {
            pieces.add(textPiece("页面地址", "text/plain", ".txt", driver.getCurrentUrl()));
        } catch (Exception ex) {
            log.warn("页面地址未写入报告 原因={}", ex.getMessage());
        }
        if (driver instanceof TakesScreenshot screenshot) {
            try {
                byte[] png = screenshot.getScreenshotAs(OutputType.BYTES);
                pieces.add(new Piece("失败截图", "image/png", ".png", png));
            } catch (Exception ex) {
                log.warn("失败截图未写入报告 原因={}", ex.getMessage());
            }
        }
        try {
            pieces.add(textPiece("页面源码", "text/html", ".html", driver.getPageSource()));
        } catch (Exception ex) {
            log.warn("页面源码未写入报告 原因={}", ex.getMessage());
        }
        addSql(pieces);
        return pieces;
    }

    /** 有执行过 SQL 时，把最后一条放进附件列表。 */
    private static void addSql(List<Piece> pieces) {
        String sql = DbClient.lastSql();
        if (sql != null && !sql.isBlank()) {
            pieces.add(textPiece("最后一次 SQL", "text/plain", ".txt", sql));
        }
    }

    /** 用 UTF-8 把文本收成一份附件。 */
    private static Piece textPiece(String name, String type, String extension, String text) {
        String body = text == null ? "" : text;
        return new Piece(name, type, extension, body.getBytes(StandardCharsets.UTF_8));
    }

    /** 写入仍在内存中的用例；已经落盘的则改结果文件。没有编号时记一行原因。 */
    private static void write(ITestResult result, List<Piece> pieces) {
        if (pieces.isEmpty()) {
            return;
        }
        String uuid = caseId(result);
        if (uuid == null) {
            log.warn("用例没有 Allure 编号，附件未写入报告");
            return;
        }
        AllureLifecycle lifecycle = Allure.getLifecycle();
        if (lifecycle.setCurrentTestCase(uuid)) {
            for (Piece piece : pieces) {
                lifecycle.addAttachment(piece.name(), piece.type(), piece.extension(), piece.body());
            }
            lifecycle.writeTestCase(uuid);
            return;
        }
        rewrite(uuid, pieces);
    }

    /** 取这条用例的 Allure 编号。结果上没有时，用刚写好的结果文件。 */
    private static String caseId(ITestResult result) {
        if (result == null) {
            return null;
        }
        Object value = result.getAttribute(CASE_ID);
        if (value instanceof String uuid && !uuid.isBlank()
                && Files.isRegularFile(resultsDir().resolve(uuid + "-result.json"))) {
            return uuid;
        }
        return newestResult(result);
    }

    /** 按类名和方法名找刚结束的那份结果。同一方法多次执行时取 stop 最晚的一份。 */
    private static String newestResult(ITestResult result) {
        String fullName = result.getTestClass().getName() + "." + result.getMethod().getMethodName();
        Path dir = resultsDir();
        if (!Files.isDirectory(dir)) {
            return null;
        }
        String found = null;
        long latest = -1;
        long now = System.currentTimeMillis();
        try (var files = Files.list(dir)) {
            for (Path file : files.filter(path -> path.getFileName().toString().endsWith("-result.json")).toList()) {
                JsonNode root = JSON.readTree(file.toFile());
                if (!fullName.equals(root.path("fullName").asText())) {
                    continue;
                }
                long stop = root.path("stop").asLong(0);
                if (stop > latest && now - stop < 120_000) {
                    latest = stop;
                    String name = file.getFileName().toString();
                    found = name.substring(0, name.length() - "-result.json".length());
                }
            }
        } catch (Exception ex) {
            log.warn("查找用例结果失败 原因={}", ex.getMessage());
        }
        return found;
    }

    /** Allure 结果目录，与运行时的 allure.results.directory 一致。 */
    private static Path resultsDir() {
        return Path.of(System.getProperty("allure.results.directory", "allure-results"));
    }

    /** 把附件文件写进结果目录，并挂到用例和失败的那一步上。 */
    private static void rewrite(String uuid, List<Piece> pieces) {
        try {
            Path dir = resultsDir();
            Path resultFile = dir.resolve(uuid + "-result.json");
            if (!Files.isRegularFile(resultFile)) {
                log.warn("用例结果文件不存在，附件未写入报告 文件={}", resultFile.getFileName());
                return;
            }
            JsonNode root = JSON.readTree(resultFile.toFile());
            if (!(root instanceof ObjectNode object)) {
                log.warn("用例结果文件无法写入附件 文件={}", resultFile.getFileName());
                return;
            }
            ArrayNode attachments = attachmentsOf(object);
            List<ObjectNode> added = new ArrayList<>();
            for (Piece piece : pieces) {
                String source = UUID.randomUUID() + "-attachment" + piece.extension();
                Files.write(dir.resolve(source), piece.body());
                ObjectNode node = JSON.createObjectNode();
                node.put("name", piece.name());
                node.put("source", source);
                node.put("type", piece.type());
                attachments.add(node);
                added.add(node);
            }
            ObjectNode step = failedStep(object);
            if (step != null) {
                ArrayNode stepAttachments = attachmentsOf(step);
                for (ObjectNode node : added) {
                    stepAttachments.add(node.deepCopy());
                }
            }
            JSON.writeValue(resultFile.toFile(), object);
        } catch (Exception ex) {
            log.warn("附件未写入报告 原因={}", ex.getMessage());
        }
    }

    /** 取出节点上的 attachments；没有则新建。 */
    private static ArrayNode attachmentsOf(ObjectNode node) {
        JsonNode current = node.get("attachments");
        if (current instanceof ArrayNode array) {
            return array;
        }
        ArrayNode created = JSON.createArrayNode();
        node.set("attachments", created);
        return created;
    }

    /** 最里层状态为 failed 或 broken 的步骤。没有则返回 null。 */
    private static ObjectNode failedStep(JsonNode node) {
        JsonNode steps = node.get("steps");
        if (steps == null || !steps.isArray()) {
            return null;
        }
        for (JsonNode step : steps) {
            ObjectNode deeper = failedStep(step);
            if (deeper != null) {
                return deeper;
            }
            String status = step.path("status").asText("");
            if (("failed".equals(status) || "broken".equals(status)) && step instanceof ObjectNode object) {
                return object;
            }
        }
        return null;
    }

    /** 一份要写入报告的附件。 */
    private record Piece(String name, String type, String extension, byte[] body) {
    }
}
