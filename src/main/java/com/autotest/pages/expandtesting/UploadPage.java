package com.autotest.pages.expandtesting;

import com.autotest.pages.BasePage;

import java.nio.file.Path;

/** 练习站的文件上传页。构造时即打开页面。 */
public class UploadPage {

    private final BasePage ui = Practice.open("upload");

    /** 选择本地文件并点击上传。 */
    public void upload(Path file) {
        ui.css("#fileInput").upload(file);
        ui.css("#fileSubmit").click();
    }

    /** 上传后整页文字，用来核对文件名是否出现。 */
    public String bodyText() {
        return ui.css("body").text();
    }
}
