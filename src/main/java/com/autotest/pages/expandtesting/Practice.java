package com.autotest.pages.expandtesting;

import com.autotest.common.config.DataLoader;
import com.autotest.pages.BasePage;

import java.time.Duration;

/** 打开 expandtesting 上的练习页。path 是站点路径，例如 download。 */
final class Practice {

    /** 禁止从外部 new。 */
    private Practice() {
    }

    /** 打开 expandtesting 上的 path。地址来自 urls.properties。 */
    static BasePage open(String path) {
        BasePage ui = new BasePage();
        ui.openPath(DataLoader.read("urls.properties", "expandtesting"), path, Duration.ofSeconds(30));
        return ui;
    }
}
