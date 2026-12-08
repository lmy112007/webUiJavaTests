package com.autotest.common.driver;

import org.openqa.selenium.WebDriver;

/**
 * 当前用例的浏览器。页面类不用传入 driver，从这里取。
 */
public final class DriverHolder {

    private static final ThreadLocal<WebDriver> CURRENT = new ThreadLocal<>();

    /** 禁止从外部 new。 */
    private DriverHolder() {
    }

    /** 绑定当前用例的浏览器。由 UiTestBase 在用例开始时调用。 */
    public static void set(WebDriver driver) {
        CURRENT.set(driver);
    }

    /** 尚未启动浏览器时抛异常。 */
    public static WebDriver get() {
        WebDriver driver = CURRENT.get();
        if (driver == null) {
            throw new IllegalStateException("当前用例没有启动浏览器");
        }
        return driver;
    }

    /** 关闭当前浏览器并清掉绑定。浏览器已经不在时直接返回。 */
    public static void quit() {
        WebDriver driver = CURRENT.get();
        CURRENT.remove();
        if (driver != null) {
            driver.quit();
        }
    }
}
