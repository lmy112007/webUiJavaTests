package com.autotest.pages;

import com.autotest.common.runtime.LogText;
import org.openqa.selenium.By;
import org.openqa.selenium.ElementClickInterceptedException;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedCondition;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;
import org.openqa.selenium.support.ui.WebDriverWait;
import lombok.extern.slf4j.Slf4j;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 已经定位到的元素。点击和填写前都会等待，默认 10 秒。
 */
@Slf4j
public final class Element {
    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private final WebDriver driver;
    private final By by;
    private final String shown;
    private final int index;
    private final String relative;
    private final int relativeIndex;

    /** 按定位符创建一个元素。index 是第几个匹配，从 0 开始。 */
    Element(WebDriver driver, By by, String shown, int index) {
        this(driver, by, shown, index, null, 0);
    }

    /** 在父元素内部再定位时使用。relative 为空表示直接按 by 查找。 */
    private Element(WebDriver driver, By by, String shown, int index, String relative, int relativeIndex) {
        this.driver = driver;
        this.by = by;
        this.shown = shown;
        this.index = index;
        this.relative = relative;
        this.relativeIndex = relativeIndex;
    }

    /** 第 n 个匹配，从 0 开始。 */
    public Element nth(int nth) {
        if (relative != null) {
            return new Element(driver, by, shown + " >> nth=" + nth, index, relative, nth);
        }
        return new Element(driver, by, shown + " >> nth=" + nth, nth);
    }

    /** 第一个匹配，等同于 nth(0)。 */
    public Element first() {
        return nth(0);
    }

    /** 在当前元素内部再找。CSS 直接写；XPath 写成 xpath=.//... */
    public Element locator(String selector) {
        return new Element(driver, by, shown + " >> " + selector, index, selector, 0);
    }

    /** 先滚进窗口再点。在窗口外或被挡住时改为脚本点击。 */
    public void click() {
        log.info("点击 locator={} url={}", shown, url());
        act("点击", element -> {
            scrollFrameIntoWindow();
            scrollIntoView(element);
            scrollContainers(element);
            centerInWindow(element);
            if (outsideWindow(element)) {
                log.info("元素在窗口外，改为脚本点击 locator={}", shown);
                scriptClick(element);
                return;
            }
            try {
                new WebDriverWait(driver, TIMEOUT).until(ExpectedConditions.elementToBeClickable(element));
                element.click();
            } catch (ElementClickInterceptedException ex) {
                log.info("点击被挡住，改为脚本点击 locator={} 挡住元素={}", shown, blocker(ex));
                scriptClick(element);
            }
        });
    }

    /** 先清空再输入。 */
    public void fill(String value) {
        fill(value, false);
    }

    /** secret 为 true 时，日志里的内容打成 ***。 */
    public void fill(String value, boolean secret) {
        log.info("填写 locator={} value={} url={}", shown, secret ? "***" : value, url());
        act("填写", element -> {
            element.clear();
            element.sendKeys(value == null ? "" : value);
        });
    }

    /** 按选项上看到的文字选择下拉项。 */
    public void selectByVisibleText(String label) {
        log.info("选择 locator={} label={} url={}", shown, label, url());
        act("选择", element -> new Select(element).selectByVisibleText(label));
    }

    /** 把本地路径填进文件框，不弹出系统选择窗口。 */
    public void upload(Path file) {
        log.info("上传文件 locator={} file={} url={}", shown, file, url());
        act("上传", element -> element.sendKeys(file.toAbsolutePath().toString()));
    }

    /** 读取元素上的可见文字。 */
    public String text() {
        log.info("读取文本 locator={} url={}", shown, url());
        String[] value = new String[1];
        act("读取文本", element -> value[0] = element.getText() == null ? "" : element.getText());
        log.info("读到文本 locator={} text={}", shown, value[0]);
        return value[0];
    }

    /** 读输入框的 value。定位符含 password 时，日志打成 ***。 */
    public String inputValue() {
        boolean secret = shown.toLowerCase().contains("password");
        log.info("读取输入值 locator={} url={}", shown, url());
        String[] value = new String[1];
        act("读取输入值", element -> {
            String property = element.getDomProperty("value");
            value[0] = property == null ? "" : property;
        });
        log.info("读到输入值 locator={} value={}", shown, secret ? "***" : value[0]);
        return value[0];
    }

    /** 等到元素出现并且可见。默认 10 秒。 */
    public void waitVisible() {
        log.info("等待可见 locator={}", shown);
        act("等待可见", element -> {
            if (!element.isDisplayed()) {
                throw new IllegalStateException("元素不可见");
            }
        });
        log.info("元素已可见 locator={}", shown);
    }

    /** 元素当前是否可操作。还没出现时会先等。 */
    public boolean enabled() {
        boolean[] value = new boolean[1];
        act("读取可操作", element -> value[0] = element.isEnabled());
        return value[0];
    }

    /** 立刻数匹配个数，不等待。一个都没有时返回 0。 */
    public int count() {
        List<WebElement> found = matched(driver);
        return found == null ? 0 : found.size();
    }

    /** 等到不可见，或从页面上消失。 */
    public void waitHidden() {
        log.info("等待隐藏 locator={}", shown);
        waitUntil("等待隐藏", new NamedCondition<>("隐藏 locator=" + shown, d -> {
            WebElement element = resolve(d);
            if (element == null) {
                return true;
            }
            try {
                return !element.isDisplayed();
            } catch (StaleElementReferenceException ex) {
                return false;
            }
        }));
        log.info("元素已隐藏 locator={}", shown);
    }

    /** 等到匹配个数等于 expected。 */
    public void waitCount(int expected) {
        log.info("等待个数 locator={} 预期={}", shown, expected);
        waitUntil("等待个数", new NamedCondition<>("个数=" + expected + " locator=" + shown, d -> {
            List<WebElement> found = matched(d);
            return found != null && found.size() == expected;
        }));
    }

    /** 等到元素不可操作。默认 10 秒。 */
    public void waitDisabled() {
        log.info("等待不可操作 locator={}", shown);
        waitUntil("等待不可操作", new NamedCondition<>("不可操作 locator=" + shown, d -> {
            WebElement element = resolve(d);
            if (element == null) {
                return false;
            }
            try {
                return !element.isEnabled();
            } catch (StaleElementReferenceException ex) {
                return false;
            }
        }));
    }

    /** 行文字包含 rowText 的那一行，第 column 列。列从 0 开始。 */
    public String cellText(String rowText, int column) {
        By row = By.xpath("//tr[contains(normalize-space(.)," + XPaths.quote(rowText) + ")]/td");
        List<WebElement> cells = waitFor("读取单元格", TIMEOUT, new NamedCondition<>("单元格 行=" + rowText + " 列=" + column, d -> {
            List<WebElement> found = d.findElements(row);
            return found.size() > column ? found : null;
        }));
        return cells.get(column).getText().trim();
    }

    /** 点击后切到新标签，返回的就是这个新标签。 */
    public WebDriver openTab() {
        log.info("打开新标签 locator={} url={}", shown, url());
        Set<String> before = new HashSet<>(driver.getWindowHandles());
        click();
        waitFor("打开新标签", Duration.ofSeconds(30), new NamedCondition<>("新标签 locator=" + shown, d -> {
            if (d.getWindowHandles().size() > before.size()) {
                return Boolean.TRUE;
            }
            return null;
        }), "没有新标签");
        for (String handle : driver.getWindowHandles()) {
            if (!before.contains(handle)) {
                driver.switchTo().window(handle);
                log.info("新标签已打开 url={}", driver.getCurrentUrl());
                return driver;
            }
        }
        throw new IllegalStateException("点击后没有新标签 locator=" + shown);
    }

    /** 点击后等到目录里出现新文件，返回该文件。 */
    public Path download(Path directory) {
        log.info("下载 locator={} 目录={} url={}", shown, directory, url());
        try {
            Files.createDirectories(directory);
        } catch (Exception ex) {
            throw new IllegalStateException("创建下载目录失败 " + directory, ex);
        }
        Set<String> before = fileNames(directory);
        click();
        Path saved = waitFor("下载", Duration.ofSeconds(20), new NamedCondition<>("下载文件 locator=" + shown, d -> newDownload(directory, before)), "没有新文件");
        log.info("下载完成 path={}", saved);
        return saved;
    }

    /** 写进日志的定位符原文。 */
    public String shown() {
        return shown;
    }

    /** 元素失效时重试一次。超时或其他失败只记一行原因。 */
    private void act(String action, ElementAction body) {
        StaleElementReferenceException last = null;
        for (int attempt = 0; attempt < 2; attempt++) {
            try {
                WebElement element = waitPresent();
                body.run(element);
                return;
            } catch (StaleElementReferenceException ex) {
                last = ex;
            } catch (TimeoutException ex) {
                logTimeout(action, TIMEOUT);
                log.debug("{}失败详情", action, ex);
                throw ex;
            } catch (RuntimeException ex) {
                log.error("{}失败 locator={} url={} 原因={}", action, shown, safeUrl(), LogText.brief(ex));
                log.debug("{}失败详情", action, ex);
                throw ex;
            }
        }
        log.error("{}失败 locator={} url={} 原因=元素已失效", action, shown, safeUrl());
        log.debug("元素已失效", last);
        throw last;
    }

    /** 等到定位符能解析出元素。默认 10 秒。 */
    private WebElement waitPresent() {
        return new WebDriverWait(driver, TIMEOUT).until(new NamedCondition<>("出现 locator=" + shown, this::resolve));
    }

    /** 用默认 10 秒等待条件成立。超时日志带上匹配个数。 */
    private void waitUntil(String action, ExpectedCondition<?> condition) {
        waitFor(action, TIMEOUT, condition, null);
    }

    /** 按给定超时等待。超时日志带上匹配个数。 */
    private <T> T waitFor(String action, Duration timeout, ExpectedCondition<T> condition) {
        return waitFor(action, timeout, condition, null);
    }

    /** reason 不为空时，超时日志写这个原因，不再写匹配个数。 */
    private <T> T waitFor(String action, Duration timeout, ExpectedCondition<T> condition, String reason) {
        try {
            return new WebDriverWait(driver, timeout).until(condition);
        } catch (TimeoutException ex) {
            if (reason == null) {
                logTimeout(action, timeout);
            } else {
                log.error("{}失败 locator={} 等待={}s url={} 原因={}",
                        action, shown, timeout.toSeconds(), safeUrl(), reason);
            }
            log.debug("{}失败详情", action, ex);
            throw ex;
        }
    }

    /** 写一行超时日志：动作、定位符、等待秒数、匹配个数、当前地址。 */
    private void logTimeout(String action, Duration timeout) {
        log.error("{}失败 locator={} 等待={}s 匹配={} url={}",
                action, shown, timeout.toSeconds(), matchedCount(), safeUrl());
    }

    /** 当前页面上的匹配个数。数的时候出错则返回「未知」。 */
    private String matchedCount() {
        try {
            List<WebElement> found = matched(driver);
            return found == null ? "0" : Integer.toString(found.size());
        } catch (RuntimeException ex) {
            return "未知";
        }
    }

    /** 从点击被拦截的异常里取出挡住点击的那个元素，只留第一行。 */
    private static String blocker(ElementClickInterceptedException ex) {
        String message = ex.getMessage();
        if (message == null) {
            return "";
        }
        String marker = "Other element would receive the click:";
        int at = message.indexOf(marker);
        String rest = at < 0 ? message : message.substring(at + marker.length()).trim();
        int newline = rest.indexOf('\n');
        if (newline < 0) {
            newline = rest.indexOf('\r');
        }
        if (newline >= 0) {
            rest = rest.substring(0, newline).trim();
        }
        if (rest.length() > 180) {
            return rest.substring(0, 180);
        }
        return rest;
    }

    /** 按序号取出一个元素。还没出现或序号超出时返回 null，让等待继续。 */
    private WebElement resolve(WebDriver d) {
        List<WebElement> found = matched(d);
        if (found == null || found.isEmpty()) {
            return null;
        }
        int chosen = relative == null ? index : relativeIndex;
        if (found.size() <= chosen) {
            return null;
        }
        return found.get(chosen);
    }

    /** 查找全部匹配。locator 指定了内部选择器时，只在父元素里找。 */
    private List<WebElement> matched(WebDriver d) {
        List<WebElement> roots = d.findElements(by);
        if (relative == null) {
            return roots;
        }
        if (roots.size() <= index) {
            return List.of();
        }
        By child;
        if (relative.startsWith("xpath=")) {
            String expression = relative.substring("xpath=".length());
            if (!expression.startsWith(".") && !expression.startsWith("/")) {
                expression = "./" + expression;
            }
            child = By.xpath(expression);
        } else {
            child = By.cssSelector(relative);
        }
        return roots.get(index).findElements(child);
    }

    /** 找出目录里点击之后新出现的文件。临时文件还在下载时返回 null。 */
    private Path newDownload(Path directory, Set<String> before) {
        try {
            if (!Files.isDirectory(directory)) {
                return null;
            }
            try (var stream = Files.list(directory)) {
                return stream
                        .filter(Files::isRegularFile)
                        .filter(path -> !path.getFileName().toString().endsWith(".crdownload"))
                        .filter(path -> !path.getFileName().toString().endsWith(".tmp"))
                        .filter(path -> !before.contains(path.getFileName().toString()))
                        .findFirst()
                        .orElse(null);
            }
        } catch (Exception ex) {
            return null;
        }
    }

    /** 点击前记下目录里已有的文件名，用来识别新文件。 */
    private Set<String> fileNames(Path directory) {
        Set<String> names = new HashSet<>();
        if (!Files.isDirectory(directory)) {
            return names;
        }
        try (var stream = Files.list(directory)) {
            stream.filter(Files::isRegularFile).forEach(path -> names.add(path.getFileName().toString()));
        } catch (Exception ignored) {
            return names;
        }
        return names;
    }

    /** 当前地址。浏览器已关闭时会抛异常。 */
    private String url() {
        return driver.getCurrentUrl();
    }

    /** 当前地址。取不到时返回空字符串，避免失败日志再抛异常。 */
    private String safeUrl() {
        try {
            return driver.getCurrentUrl();
        } catch (Exception ex) {
            return "";
        }
    }

    /** 当前页在 iframe 里时，先把这个框架滚进外层窗口。 */
    private void scrollFrameIntoWindow() {
        if (driver instanceof JavascriptExecutor executor) {
            executor.executeScript(
                    "const frame = window.frameElement;"
                            + "if (frame) { frame.scrollIntoView({block:'center'}); }");
        }
    }

    /** 把元素滚到可视区域中间。 */
    void scrollIntoView(WebElement element) {
        if (driver instanceof JavascriptExecutor executor) {
            executor.executeScript("arguments[0].scrollIntoView({block:'center'})", element);
        }
    }

    /** 再滚动一次，让元素中心落在窗口中部。 */
    private void centerInWindow(WebElement element) {
        if (driver instanceof JavascriptExecutor executor) {
            executor.executeScript(
                    "const rect = arguments[0].getBoundingClientRect();"
                            + "const delta = rect.top + rect.height / 2 - window.innerHeight / 2;"
                            + "window.scrollBy(0, delta);",
                    element);
        }
    }

    /** 元素在内部滚动容器里时，把容器滚到能看到它。 */
    private void scrollContainers(WebElement element) {
        if (driver instanceof JavascriptExecutor executor) {
            executor.executeScript(
                    "let node = arguments[0].parentElement;"
                            + "while (node) {"
                            + "const style = getComputedStyle(node);"
                            + "const canScroll = /(auto|scroll|overlay)/.test(style.overflowY)"
                            + " && node.scrollHeight > node.clientHeight + 1;"
                            + "if (canScroll) {"
                            + "const rect = arguments[0].getBoundingClientRect();"
                            + "const parent = node.getBoundingClientRect();"
                            + "node.scrollTop += rect.top - parent.top - (node.clientHeight - rect.height) / 2;"
                            + "}"
                            + "node = node.parentElement;"
                            + "}",
                    element);
        }
    }

    /** 元素中心仍在窗口外面时返回 true，点击会改走脚本。 */
    private boolean outsideWindow(WebElement element) {
        if (!(driver instanceof JavascriptExecutor executor)) {
            return false;
        }
        Object inside = executor.executeScript(
                "const rect = arguments[0].getBoundingClientRect();"
                        + "const mid = rect.top + rect.height / 2;"
                        + "return mid < 0 || mid > window.innerHeight;",
                element);
        return Boolean.TRUE.equals(inside);
    }

    /** 用脚本点击，不依赖元素是否在窗口内。 */
    private void scriptClick(WebElement element) {
        if (driver instanceof JavascriptExecutor executor) {
            executor.executeScript("arguments[0].click();", element);
        }
    }

    /** 对已经等到的元素执行一次操作。 */
    @FunctionalInterface
    private interface ElementAction {
        /** 拿到元素后执行点击、填写或其他动作。 */
        void run(WebElement element);
    }

    private static final class NamedCondition<T> implements ExpectedCondition<T> {
        private final String label;
        private final java.util.function.Function<WebDriver, T> body;

        /** label 会写进超时信息，避免只看到一段 lambda。 */
        private NamedCondition(String label, java.util.function.Function<WebDriver, T> body) {
            this.label = label;
            this.body = body;
        }

        /** 执行等待条件。返回 null 表示还没满足。 */
        @Override
        public T apply(WebDriver input) {
            return body.apply(input);
        }

        /** 超时信息里显示的条件名称。 */
        @Override
        public String toString() {
            return label;
        }
    }
}
