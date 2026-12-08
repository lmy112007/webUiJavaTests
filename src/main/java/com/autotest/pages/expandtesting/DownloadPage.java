package com.autotest.pages.expandtesting;

import com.autotest.common.config.Settings;
import com.autotest.pages.BasePage;

import java.nio.file.Path;

/** 练习站的文件下载页。构造时即打开页面。 */
public class DownloadPage {

    private final BasePage ui;

    /** 打开下载页，并让长链接可以换行，避免点不到。 */
    public DownloadPage() {
        ui = Practice.open("download");
        ui.runScript("document.querySelectorAll('#core a').forEach((link) => { link.style.overflowWrap = 'anywhere'; });");
    }

    /** 下载 some-file.txt 到 test-results/downloads。 */
    public Path downloadSample() {
        Path directory = Settings.root().resolve("test-results").resolve("downloads");
        return ui.css("a[href='download/some-file.txt']").download(directory);
    }
}
