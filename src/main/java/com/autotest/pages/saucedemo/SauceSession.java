package com.autotest.pages.saucedemo;

import com.autotest.common.config.DataLoader;
import com.autotest.pages.RoleSession;

/** 恢复或重新登录 SauceDemo 的 standard 账号。登录态写在 .auth。 */
public final class SauceSession {

    /** 禁止从外部 new。 */
    private SauceSession() {
    }

    /** Cookie 可用则直接进入商品页，否则重新登录并保存。 */
    public static void enterStandard() {
        RoleSession.enter("roleStandard", DataLoader.read("urls.properties", "saucedemo"), SauceSession::login);
    }

    /** 用 accounts.properties 里的 roleStandard 账号登录，并等到商品页打开。 */
    private static void login() {
        String[] account = RoleSession.roleAccount("roleStandard");
        LoginPage login = new LoginPage();
        login.open();
        login.submit(account[0], account[1]);
        new InventoryPage().waitUntilOpen();
    }
}
