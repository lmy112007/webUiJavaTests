package com.autotest.pages.saucedemo;

import com.autotest.common.config.DataLoader;
import com.autotest.pages.BasePage;
import com.autotest.pages.Element;

/** SauceDemo 登录页。 */
public class LoginPage {

    private final BasePage ui = new BasePage();

    /** 打开登录页。地址来自 urls.properties 的 saucedemo。 */
    public void open() {
        ui.open(DataLoader.read("urls.properties", "saucedemo"));
    }

    /** 填写并提交。密码在日志里打成 ***。 */
    public void submit(String username, String password) {
        ui.css("[data-test='username']").fill(username);
        ui.css("[data-test='password']").fill(password, true);
        ui.css("[data-test='login-button']").click();
    }

    /** 登录页上的标志，用来确认还停在登录页。 */
    public Element logo() {
        return ui.css(".login_logo");
    }

    /** 标志上的文字。 */
    public String title() {
        return logo().text();
    }
}
