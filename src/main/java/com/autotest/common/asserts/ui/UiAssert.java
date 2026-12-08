package com.autotest.common.asserts.ui;

import com.autotest.common.driver.DriverHolder;
import com.autotest.pages.Element;
import com.autotest.pages.XPaths;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.WebDriverWait;
import lombok.extern.slf4j.Slf4j;

import java.time.Duration;

/**
 * 界面断言。desc 写入日志和失败信息。不等待的比较立刻失败，等待类默认 10 秒。
 */
@Slf4j
public final class UiAssert {
    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    /** 禁止从外部 new。 */
    private UiAssert() {
    }

    /** 预期和实际必须相等。desc 写入日志和失败信息。 */
    public static void assertEqual(Object actual, Object expected, String desc) {
        log.info("断言相等 {} 预期={} 实际={}", desc, expected, actual);
        if (actual == null ? expected != null : !actual.equals(expected)) {
            throw new AssertionError(desc + " 不相等: 预期=" + expected + " 实际=" + actual);
        }
    }

    /** 实际文本必须包含预期片段。 */
    public static void assertContains(String actual, String expected, String desc) {
        log.info("断言包含 {} 预期片段={} 实际={}", desc, expected, actual);
        if (actual == null || !actual.contains(expected)) {
            throw new AssertionError(desc + " 未包含 " + expected + ": 实际=" + actual);
        }
    }

    /** 元素在 10 秒内可见。 */
    public static void assertVisible(Element element, String desc) {
        log.info("断言可见 {}", desc);
        element.waitVisible();
        log.info("元素可见 {}", desc);
    }

    /** 元素在 10 秒内不可见或消失。 */
    public static void assertHidden(Element element, String desc) {
        log.info("断言不可见 {}", desc);
        element.waitHidden();
        log.info("元素不可见 {}", desc);
    }

    /** 元素在 10 秒内不可操作。 */
    public static void assertDisabled(Element element, String desc) {
        log.info("断言不可操作 {}", desc);
        element.waitDisabled();
        log.info("元素不可操作 {}", desc);
    }

    /** 匹配个数在 10 秒内等于 count。 */
    public static void assertCount(Element element, int count, String desc) {
        log.info("断言个数 {} 预期={}", desc, count);
        element.waitCount(count);
        log.info("个数相符 {}", desc);
    }

    /** 页面上出现这段完整文案即通过。 */
    public static void assertMessage(String text, String desc) {
        log.info("断言提示 {} 文案={}", desc, text);
        WebDriver driver = DriverHolder.get();
        By by = By.xpath(XPaths.innermost(text, true));
        try {
            new WebDriverWait(driver, TIMEOUT).until(d -> {
                var found = d.findElements(by);
                return !found.isEmpty() && found.get(0).isDisplayed();
            });
        } catch (RuntimeException ex) {
            throw new AssertionError(desc + " 未出现文案 " + text);
        }
        log.info("提示已出现 {}", desc);
    }

    /** 找到包含 rowText 的行，核对第 column 列。列从 0 开始。 */
    public static void assertCell(String rowText, int column, String expected, String desc) {
        log.info("断言单元格 {} 行={} 列={} 预期={}", desc, rowText, column, expected);
        WebDriver driver = DriverHolder.get();
        By by = By.xpath("//tr[contains(normalize-space(.)," + XPaths.quote(rowText) + ")]/td");
        String actual;
        try {
            actual = new WebDriverWait(driver, TIMEOUT).until(d -> {
                var cells = d.findElements(by);
                if (cells.size() <= column) {
                    return null;
                }
                return cells.get(column).getText().trim();
            });
        } catch (RuntimeException ex) {
            throw new AssertionError(desc + " 未找到单元格 行=" + rowText + " 列=" + column);
        }
        if (!expected.equals(actual)) {
            throw new AssertionError(desc + " 不相等: 预期=" + expected + " 实际=" + actual);
        }
        log.info("单元格相符 {}", desc);
    }
}
