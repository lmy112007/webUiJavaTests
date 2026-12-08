package com.autotest.pages;

import com.autotest.common.driver.DriverHolder;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.WebDriverWait;
import lombok.extern.slf4j.Slf4j;

import java.time.Duration;
import java.util.List;

/**
 * 打开、查找、进入框架。不负责启动浏览器。
 */
@Slf4j
public class BasePage {

    protected final WebDriver driver;

    /** 使用当前用例已经打开的浏览器。 */
    public BasePage() {
        this(DriverHolder.get());
    }

    /** 使用传入的浏览器。新标签页打开后用返回的 driver 再包一层。 */
    public BasePage(WebDriver driver) {
        this.driver = driver;
    }

    /** 打开地址，页面加载最多等 30 秒。 */
    public void open(String url) {
        open(url, Duration.ofSeconds(30));
    }

    /** 打开地址。超时后地址栏可能仍停在 data:,。 */
    public void open(String url, Duration timeout) {
        log.info("打开页面 {} timeout={}ms", url, timeout.toMillis());
        driver.manage().timeouts().pageLoadTimeout(timeout);
        long started = System.nanoTime();
        driver.get(url);
        log.info("打开完成 url={} 耗时={}s", driver.getCurrentUrl(), (System.nanoTime() - started) / 1_000_000_000.0);
    }

    /** 把站点根地址和路径拼起来再打开。 */
    public void openPath(String root, String path) {
        openPath(root, path, Duration.ofSeconds(30));
    }

    /** 把站点根地址和路径拼起来再打开，并指定超时。 */
    public void openPath(String root, String path, Duration timeout) {
        String base = root.endsWith("/") ? root : root + "/";
        String suffix = path.startsWith("/") ? path.substring(1) : path;
        open(base + suffix, timeout);
    }

    /** 按 CSS 定位。此时还不查找，点击或读取时才等元素出现。 */
    public Element css(String selector) {
        return new Element(driver, By.cssSelector(selector), selector, 0);
    }

    /** 按 XPath 定位。此时还不查找。 */
    public Element xpath(String expression) {
        return new Element(driver, By.xpath(expression), expression, 0);
    }

    /** 文字包含 text 的最内层元素。 */
    public Element byText(String text) {
        return xpath(XPaths.innermost(text, false)).first();
    }

    /** 文字与 text 完全相同的最内层元素。 */
    public Element byExactText(String text) {
        return xpath(XPaths.innermost(text, true)).first();
    }

    /** 按钮文字包含 name 的 button 或 role=button。 */
    public Element byButton(String name) {
        return xpath(XPaths.button(name));
    }

    /** 按 placeholder、aria-label 或左侧标签找输入框。名称里的 * 会去掉。 */
    public Element byTextbox(String name) {
        return xpath(XPaths.textbox(name)).first();
    }

    /** 表格或日历单元格。description 可用来匹配 aria-label 或 title。 */
    public Element byCell(String name, String description) {
        return xpath(XPaths.cell(name, description));
    }

    /** 没有文字的按钮。多个时用 nth 指定，从 0 开始。 */
    public Element emptyButtons() {
        return xpath("//button[normalize-space(.)='']");
    }

    /** 进入 iframe。之后的查找都在这个框架里，直到 defaultContent。 */
    public BasePage frame(String css) {
        log.info("进入框架 css={} url={}", css, driver.getCurrentUrl());
        WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(10));
        WebElement frame = wait.until(d -> d.findElement(By.cssSelector(css)));
        driver.switchTo().frame(frame);
        return this;
    }

    /** 从 iframe 回到主页面。 */
    public void defaultContent() {
        driver.switchTo().defaultContent();
    }

    /** 当前地址栏里的地址。 */
    public String url() {
        return driver.getCurrentUrl();
    }

    /** 在当前页面执行脚本。 */
    public void runScript(String script) {
        if (driver instanceof JavascriptExecutor executor) {
            executor.executeScript(script);
        }
    }

    /** 立刻查找全部匹配，不等待。一个都没有时返回空列表。 */
    public List<WebElement> findAll(By by) {
        return driver.findElements(by);
    }
}
