package com.autotest.pages.expandtesting;

import com.autotest.pages.BasePage;
import com.autotest.pages.Element;

/** 练习站动态控件页。输入框初始不可编辑。 */
public class ControlsPage {

    private final BasePage ui = Practice.open("dynamic-controls");

    /** 示例输入框。页面刚打开时不可编辑。 */
    public Element inputBox() {
        return ui.css("#input-example input");
    }
}
