package com.autotest.pages.expandtesting;

import com.autotest.pages.BasePage;

/** 练习站的提示信息页。构造时即打开页面。 */
public class NoticePage {

    private final BasePage ui = Practice.open("notification-message");

    /** 重新加载，提示文案会变化。 */
    public void loadNew() {
        ui.css("a[href='/notification-message']").click();
    }

    /** 当前提示条上的文字。 */
    public String message() {
        return ui.css("#flash").text();
    }
}
