package com.autotest.pages.expandtesting;

import com.autotest.pages.BasePage;
import com.autotest.pages.Element;

/** 练习站的添加和删除按钮页。构造时即打开页面。 */
public class ElementsPage {

    private final BasePage ui = Practice.open("add-remove-elements");

    /** 点一次「Add Element」，页面上多一个删除按钮。 */
    public void add() {
        ui.byButton("Add Element").click();
    }

    /** 当前全部删除按钮。配合 assertCount 或 waitCount。 */
    public Element deleteButtons() {
        return ui.css("#elements button");
    }
}
