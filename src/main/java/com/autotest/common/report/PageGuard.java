package com.autotest.common.report;

import com.autotest.common.config.Settings;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.NoAlertPresentException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.devtools.DevTools;
import org.openqa.selenium.devtools.HasDevTools;
import org.openqa.selenium.devtools.v158.log.Log;
import org.openqa.selenium.devtools.v158.network.Network;
import org.openqa.selenium.devtools.v158.runtime.Runtime;
import lombok.extern.slf4j.Slf4j;
import org.testng.ITestResult;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Chrome 上收集控制台 error、脚本异常、HTTP 5xx、横向溢出、破图和意外弹窗。
 * 用例通过后由基类核对，有未忽略的问题则失败。4xx 与 warning 只写入报告。
 * Chrome 过旧时跳过巡检，点击和断言仍继续。
 */
@Slf4j
public final class PageGuard {
    private static final ThreadLocal<State> CURRENT = new ThreadLocal<>();

    /** 禁止从外部 new。 */
    private PageGuard() {
    }

    /** 用例开始时挂上控制台、脚本异常和网络监听。协议不匹配时跳过。 */
    public static void start(WebDriver driver) {
        State state = new State();
        CURRENT.set(state);
        if (!(driver instanceof HasDevTools hasDevTools)) {
            log.warn("当前浏览器不能做页面巡检");
            return;
        }
        DevTools devTools = hasDevTools.getDevTools();
        try {
            devTools.createSession();
        } catch (Exception ex) {
            log.warn("页面巡检未启动。Selenium 4.54 只附带较新的 Chrome 协议，当前浏览器过旧时点击和核对仍会继续。原因={}", ex.getMessage());
            return;
        }
        state.devTools = devTools;
        devTools.send(Log.enable());
        devTools.addListener(Log.entryAdded(), entry -> {
            String level = String.valueOf(entry.getLevel());
            String text = entry.getText() == null ? "" : entry.getText();
            if ("ERROR".equalsIgnoreCase(level)) {
                state.consoleErrors.add(text);
            } else if ("WARNING".equalsIgnoreCase(level)) {
                state.notes.add("控制台 warning " + text);
            }
        });
        devTools.send(Runtime.enable());
        devTools.addListener(Runtime.exceptionThrown(), event -> {
            String text = event.getExceptionDetails().getText();
            var exception = event.getExceptionDetails().getException();
            if (exception.isPresent() && exception.get().getDescription().isPresent()) {
                text = text + " " + exception.get().getDescription().get();
            }
            state.scriptErrors.add(text);
        });
        devTools.send(Network.enable(Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty()));
        devTools.addListener(Network.responseReceived(), event -> {
            int status = event.getResponse().getStatus();
            String url = event.getResponse().getUrl();
            if (status >= 500) {
                state.serverErrors.add(status + " " + url);
            } else if (status >= 400) {
                state.notes.add("HTTP " + status + " " + url);
            }
        });
    }

    /** 读取方法上的 @GuardIgnore，记下本条用例允许出现的错误片段。 */
    public static void applyIgnore(Method method) {
        State state = CURRENT.get();
        if (state == null || method == null) {
            return;
        }
        GuardIgnore ignore = method.getAnnotation(GuardIgnore.class);
        if (ignore == null) {
            return;
        }
        state.consoleIgnore.addAll(List.of(ignore.console()));
        state.scriptIgnore.addAll(List.of(ignore.script()));
    }

    /** 每个步骤结束时检查横向溢出、破图和意外弹窗。step 是步骤名。 */
    public static void checkLayout(String step) {
        State state = CURRENT.get();
        WebDriver driver = currentDriver();
        if (state == null || driver == null) {
            return;
        }
        checkDialog(driver, state);
        if (!(driver instanceof JavascriptExecutor executor)) {
            return;
        }
        Object raw = executor.executeScript(
                "const doc = document.documentElement;"
                        + "const broken = Array.from(document.images)"
                        + ".filter(img => img.complete && img.naturalWidth === 0).length;"
                        + "return {scrollWidth: doc.scrollWidth, clientWidth: doc.clientWidth, broken: broken};");
        if (!(raw instanceof java.util.Map<?, ?> map)) {
            return;
        }
        int scrollWidth = number(map.get("scrollWidth"));
        int clientWidth = number(map.get("clientWidth"));
        int broken = number(map.get("broken"));
        int tolerance = Settings.get().overflowTolerance();
        if (scrollWidth > clientWidth + tolerance) {
            state.layout.add(step + " 横向溢出 scrollWidth=" + scrollWidth + " clientWidth=" + clientWidth);
        }
        if (broken > 0) {
            state.layout.add(step + " 破图 " + broken + " 张");
        }
    }

    /** 用例通过后调用。有未忽略的控制台错误、脚本异常、5xx 或布局问题时失败。 */
    public static void assertClean() {
        State state = CURRENT.get();
        if (state == null) {
            return;
        }
        List<String> problems = new ArrayList<>();
        for (String message : state.scriptErrors) {
            if (!ignored(message, state.scriptIgnore)) {
                problems.add("脚本异常 " + message);
            }
        }
        for (String message : state.consoleErrors) {
            if (message != null && (message.contains("unload is not allowed")
                    || message.startsWith("Failed to load resource:"))) {
                state.notes.add("控制台 error " + message);
                continue;
            }
            if (!ignored(message, state.consoleIgnore)) {
                problems.add("控制台 error " + message);
            }
        }
        problems.addAll(state.serverErrors);
        int limit = Settings.get().layoutLimit();
        for (int i = 0; i < state.layout.size() && i < limit; i++) {
            problems.add(state.layout.get(i));
        }
        if (!problems.isEmpty()) {
            throw new AssertionError("页面巡检未通过: " + String.join("；", problems));
        }
    }

    /** 把 4xx 和 warning 写回这条用例的报告，不导致用例失败。 */
    public static void attachNotes(ITestResult result) {
        State state = CURRENT.get();
        if (state == null || state.notes.isEmpty()) {
            return;
        }
        int limit = Settings.get().noteLimit();
        List<String> lines = state.notes.subList(0, Math.min(limit, state.notes.size()));
        FailureEvidence.attachText(result, "页面巡检记录", String.join("\n", lines));
    }

    /** 关闭 DevTools 并清掉本条用例收集到的问题。 */
    public static void stop() {
        State state = CURRENT.get();
        CURRENT.remove();
        if (state != null && state.devTools != null) {
            try {
                state.devTools.close();
            } catch (Exception ex) {
                log.debug("关闭 DevTools 失败 原因={}", ex.getMessage());
            }
        }
    }

    /** 有意外弹窗时记下文案并点掉。没有弹窗则跳过。 */
    private static void checkDialog(WebDriver driver, State state) {
        try {
            String text = driver.switchTo().alert().getText();
            driver.switchTo().alert().accept();
            state.layout.add("意外弹窗 " + text);
        } catch (NoAlertPresentException ignored) {
            // 没有弹窗
        }
    }

    /** 原文包含任一片段则视为已知问题。 */
    private static boolean ignored(String message, List<String> fragments) {
        for (String fragment : fragments) {
            if (message != null && message.contains(fragment)) {
                return true;
            }
        }
        return false;
    }

    /** 把脚本返回的数字转成 int。不是数字时按 0。 */
    private static int number(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        return 0;
    }

    /** 取当前浏览器。还没启动时返回 null。 */
    private static WebDriver currentDriver() {
        try {
            return com.autotest.common.driver.DriverHolder.get();
        } catch (IllegalStateException ex) {
            return null;
        }
    }

    private static final class State {
        private DevTools devTools;
        private final List<String> consoleErrors = new ArrayList<>();
        private final List<String> scriptErrors = new ArrayList<>();
        private final List<String> serverErrors = new ArrayList<>();
        private final List<String> layout = new ArrayList<>();
        private final List<String> notes = new ArrayList<>();
        private final List<String> consoleIgnore = new ArrayList<>();
        private final List<String> scriptIgnore = new ArrayList<>();
    }
}
