package com.autotest.pages.expandtesting;

import com.autotest.pages.BasePage;

/** 练习站 iframe 里的订阅表单。构造时进入 #email-subscribe。 */
public class SubscribePage {

    private final BasePage panel;

    /** 打开 iframe 练习页并进入订阅框架。 */
    public SubscribePage() {
        panel = Practice.open("iframe").frame("#email-subscribe");
    }

    /** 在框架里填写邮箱并订阅。 */
    public void subscribe(String email) {
        panel.css("#email").fill(email);
        panel.css("#btn-subscribe").click();
    }

    /** 订阅成功后的提示文字。 */
    public String successText() {
        return panel.css("#success-message").text();
    }
}
