package com.autotest.pages.expandtesting;

import com.autotest.pages.BasePage;

/** 会触发脚本异常的练习页。已知错误用 @GuardIgnore 忽略。 */
public class ScriptErrorPage {

    private final BasePage ui = Practice.open("javascript-error");

    /** 页面标题，用来确认页面已经打开。 */
    public String title() {
        return ui.css("h1").text();
    }
}
