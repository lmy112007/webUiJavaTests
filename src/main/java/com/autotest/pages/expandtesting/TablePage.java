package com.autotest.pages.expandtesting;

/** 练习站表格页。构造时打开页面，用 UiAssert.assertCell 核对单元格。 */
public class TablePage {

    /** 打开表格练习页。 */
    public TablePage() {
        Practice.open("tables");
    }
}
