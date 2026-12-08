package com.autotest.common.driver;

import com.autotest.common.config.Settings;
import org.openqa.selenium.Dimension;
import org.openqa.selenium.PageLoadStrategy;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import lombok.extern.slf4j.Slf4j;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/**
 * 启动 Chrome。驱动由 Selenium Manager 下载。firefox 和 webkit 不在本框架范围内。
 */
@Slf4j
public final class DriverFactory {

    /** 禁止从外部 new。 */
    private DriverFactory() {
    }

    /** 有头或无头由 HEADLESS 决定。TLS_MAX=1.2 时限制为 TLS 1.2。 */
    public static ChromeDriver create(Settings settings) {
        String browser = settings.browser().toLowerCase();
        if (!browser.equals("chrome") && !browser.equals("chromium")) {
            throw new IllegalStateException("当前框架只支持 Chrome，实际 BROWSER=" + settings.browser());
        }
        Path downloadDir = Settings.root().resolve("test-results").resolve("downloads");
        try {
            Files.createDirectories(downloadDir);
        } catch (Exception ex) {
            throw new IllegalStateException("创建下载目录失败 " + downloadDir, ex);
        }
        ChromeOptions options = new ChromeOptions();
        options.setPageLoadStrategy(PageLoadStrategy.EAGER);
        options.addArguments("--window-size=" + settings.viewportWidth() + "," + settings.viewportHeight());
        options.addArguments("--remote-allow-origins=*");
        if ("1.2".equals(settings.tlsMax())) {
            options.addArguments("--disable-quic");
            options.addArguments("--ssl-version-max=tls1.2");
        }
        if (settings.headless()) {
            options.addArguments("--headless=new");
        }
        Map<String, Object> prefs = new HashMap<>();
        prefs.put("download.default_directory", downloadDir.toAbsolutePath().toString());
        prefs.put("download.prompt_for_download", false);
        prefs.put("safebrowsing.enabled", true);
        options.setExperimentalOption("prefs", prefs);
        ChromeDriver driver = new ChromeDriver(options);
        driver.manage().timeouts().implicitlyWait(Duration.ZERO);
        driver.manage().window().setSize(new Dimension(settings.viewportWidth(), settings.viewportHeight()));
        Map<String, Object> download = new HashMap<>();
        download.put("behavior", "allow");
        download.put("downloadPath", downloadDir.toAbsolutePath().toString());
        try {
            driver.executeCdpCommand("Browser.setDownloadBehavior", download);
        } catch (Exception ex) {
            log.warn("设置下载目录失败，继续使用 Chrome 首选项 原因={}", ex.getMessage());
        }
        log.info("浏览器已启动 headless={} viewport={}x{}", settings.headless(), settings.viewportWidth(), settings.viewportHeight());
        return driver;
    }
}
