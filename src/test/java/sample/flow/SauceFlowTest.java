package sample.flow;

import com.autotest.common.checks.OrderAssert;
import com.autotest.common.config.DataLoader;
import com.autotest.common.report.AllureStep;
import com.autotest.common.runtime.UiTestBase;
import com.autotest.pages.RoleSession;
import com.autotest.pages.saucedemo.CheckoutPage;
import com.autotest.pages.saucedemo.InventoryPage;
import com.autotest.pages.saucedemo.LoginPage;
import com.autotest.pages.saucedemo.SauceSession;
import io.qameta.allure.Allure;
import io.qameta.allure.Description;
import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import lombok.extern.slf4j.Slf4j;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import static com.autotest.common.asserts.ui.UiAssert.assertContains;
import static com.autotest.common.asserts.ui.UiAssert.assertEqual;
import static com.autotest.common.asserts.ui.UiAssert.assertHidden;
import static com.autotest.common.asserts.ui.UiAssert.assertMessage;
import static com.autotest.common.asserts.ui.UiAssert.assertVisible;

@Slf4j
@Feature("SauceDemo")
public class SauceFlowTest extends UiTestBase {

    @DataProvider(name = "loginRejected")
    public Object[][] loginRejected() {
        return new Object[][]{
                {"用户名为空", "", "roleStandardPassword", "Epic sadface: Username is required"},
                {"密码为空", "standard_user", "", "Epic sadface: Password is required"},
                {"账号密码不匹配", "not_a_user", "wrong_password", "Epic sadface: Username and password do not match any user in this service"},
                {"锁定账号", "locked_out_user", "roleStandardPassword", "Epic sadface: Sorry, this user has been locked out."}
        };
    }

    @Test(dataProvider = "loginRejected", groups = {"smoke", "ui"})
    @Story("登录被拒绝")
    @Severity(SeverityLevel.NORMAL)
    @Description("提交不合法的登录信息，核对登录页上的失败提示，不进入商品页。")
    public void loginRejected(String msg, String username, String password, String message) {
        AllureStep.title("登录被拒绝时显示对应文案");
        Allure.parameter("数据", msg);
        log.info("用例数据 {}", msg);
        String actualPassword = "roleStandardPassword".equals(password)
                ? RoleSession.roleAccount("roleStandard")[1]
                : password;
        LoginPage login = new LoginPage();
        AllureStep.run("打开登录页", () -> {
            login.open();
            assertEqual(login.title(), "Swag Labs", "登录页标题");
        });
        AllureStep.run("提交登录", () -> {
            login.submit(username, actualPassword);
            assertMessage(message, "登录失败提示");
        });
    }

    @DataProvider(name = "checkoutRejected")
    public Object[][] checkoutRejected() {
        return new Object[][]{
                {"名字为空", "first", "Error: First Name is required"},
                {"姓为空", "last", "Error: Last Name is required"},
                {"邮编为空", "postal", "Error: Postal Code is required"}
        };
    }

    @Test(dataProvider = "checkoutRejected", groups = {"ui"})
    @Story("结算信息被拒绝")
    @Severity(SeverityLevel.NORMAL)
    @Description("使用已保存的登录态进入结算页，缺少姓名或邮编时停在错误提示，不出现完成页。")
    public void checkoutInfoRejected(String msg, String blank, String message) {
        AllureStep.title("结算信息不完整时显示对应文案");
        Allure.parameter("数据", msg);
        log.info("用例数据 {}", msg);
        String firstName = "first".equals(blank) ? "" : DataLoader.read("contact.properties", "firstName");
        String lastName = "last".equals(blank) ? "" : DataLoader.read("contact.properties", "lastName");
        String postalCode = "postal".equals(blank) ? "" : DataLoader.read("contact.properties", "postalCode");
        SauceSession.enterStandard();
        InventoryPage inventory = new InventoryPage();
        CheckoutPage checkout = new CheckoutPage();
        AllureStep.run("进入结算信息页", () -> {
            inventory.open();
            inventory.addToCart(DataLoader.read("goods.properties", "backpack"));
            inventory.openCart();
            checkout.start();
            assertVisible(checkout.continueButton(), "继续按钮");
        });
        AllureStep.run("提交不完整的结算信息", () -> {
            checkout.fillInfo(firstName, lastName, postalCode);
            checkout.clickContinue();
            assertMessage(message, "结算失败提示");
        });
    }

    @Test(groups = {"smoke", "ui", "db"})
    @Story("结算后核对订单")
    @Severity(SeverityLevel.CRITICAL)
    @Description("使用已保存的登录态打开商品页，加购背包并完成结算，再按订单号核对数据库。")
    public void checkoutThenCheckOrder() {
        AllureStep.title("登录并完成结算后核对已支付订单");
        Allure.parameter("数据", "可登录账号");
        log.info("用例数据 {}", "可登录账号");
        SauceSession.enterStandard();
        InventoryPage inventory = new InventoryPage();
        CheckoutPage checkout = new CheckoutPage();
        AllureStep.run("打开商品页", () -> {
            inventory.open();
            assertVisible(inventory.addButton(DataLoader.read("goods.properties", "backpack")), "背包加购按钮");
        });
        AllureStep.run("将背包加入购物车并提交订单", () -> {
            inventory.addToCart(DataLoader.read("goods.properties", "backpack"));
            inventory.openCart();
            checkout.start();
            checkout.fillInfo(
                    DataLoader.read("contact.properties", "firstName"),
                    DataLoader.read("contact.properties", "lastName"),
                    DataLoader.read("contact.properties", "postalCode"));
            checkout.clickContinue();
            checkout.finish();
            assertEqual(checkout.completeHeader(), "Thank you for your order!", "下单完成文案");
        });
        AllureStep.run("退出登录", () -> {
            checkout.backToProducts();
            inventory.logout();
            assertVisible(new LoginPage().logo(), "退出后的登录标识");
        });
        AllureStep.run("按订单号核对数据库订单", () -> new OrderAssert().paidOrder(OrderAssert.DEMO_ORDER_NO));
    }

    @Test(groups = {"ui"})
    @Story("角标数量")
    @Severity(SeverityLevel.NORMAL)
    @Description("使用已保存的登录态打开商品页，核对未加购、加购和移除时的角标。")
    public void cartBadge() {
        AllureStep.title("加购和移除后购物车角标随之变化");
        Allure.parameter("数据", "加购后角标变化");
        SauceSession.enterStandard();
        InventoryPage inventory = new InventoryPage();
        AllureStep.run("打开商品页", () -> {
            inventory.open();
            assertHidden(inventory.badge(), "未加购时的购物车角标");
        });
        AllureStep.run("加购一件", () -> {
            inventory.addToCart(DataLoader.read("goods.properties", "backpack"));
            assertEqual(inventory.badge().text(), "1", "购物车角标");
        });
        AllureStep.run("再加购一件", () -> {
            inventory.addToCart("sauce-labs-bike-light");
            assertEqual(inventory.badge().text(), "2", "购物车角标");
        });
        AllureStep.run("移除一件", () -> {
            inventory.remove(DataLoader.read("goods.properties", "backpack"));
            assertEqual(inventory.badge().text(), "1", "购物车角标");
        });
    }

    @Test(groups = {"ui"})
    @Story("排序")
    @Severity(SeverityLevel.NORMAL)
    @Description("使用已保存的登录态打开商品页，选择价格从低到高，核对列表第一件。")
    public void sortProducts() {
        AllureStep.title("按价格从低到高排序后第一件商品变化");
        Allure.parameter("数据", "价格从低到高");
        SauceSession.enterStandard();
        InventoryPage inventory = new InventoryPage();
        AllureStep.run("打开商品页并按价格排序", () -> {
            inventory.open();
            inventory.sortByPriceLowToHigh();
            assertEqual(inventory.itemName(0), "Sauce Labs Onesie", "价格最低的商品");
        });
    }

    @Test(groups = {"ui"})
    @Story("新标签")
    @Severity(SeverityLevel.MINOR)
    @Description("使用已保存的登录态打开商品页，点击页脚 Twitter，核对新标签地址。")
    public void socialLinkNewTab() {
        AllureStep.title("页脚外链在新标签打开");
        Allure.parameter("数据", "页脚外链新开标签");
        SauceSession.enterStandard();
        InventoryPage inventory = new InventoryPage();
        AllureStep.run("打开商品页", inventory::open);
        AllureStep.run("点击页脚外链", () -> {
            inventory.openTwitter();
            assertContains(inventoryUrl(), "saucelabs", "新标签地址");
        });
    }

    private static String inventoryUrl() {
        return com.autotest.common.driver.DriverHolder.get().getCurrentUrl();
    }
}
