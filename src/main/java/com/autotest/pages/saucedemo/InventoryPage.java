package com.autotest.pages.saucedemo;

import com.autotest.common.config.DataLoader;
import com.autotest.pages.BasePage;
import com.autotest.pages.Element;
import org.openqa.selenium.WebDriver;

/** SauceDemo 商品页。先登录，或调用 SauceSession.enterStandard。 */
public class InventoryPage {

    private final BasePage ui = new BasePage();

    /** 打开商品列表。地址来自 urls.properties 的 saucedemo。 */
    public void open() {
        ui.openPath(DataLoader.read("urls.properties", "saucedemo"), "inventory.html");
    }

    /** 等到背包的加购按钮出现，用来确认已经进入商品页。 */
    public void waitUntilOpen() {
        addButton(DataLoader.read("goods.properties", "backpack")).waitVisible();
    }

    /** product 是 data-test 里的商品短名，例如 sauce-labs-backpack。 */
    public Element addButton(String product) {
        return ui.css("[data-test='add-to-cart-" + product + "']");
    }

    /** 把指定商品加入购物车。product 写法同 addButton。 */
    public void addToCart(String product) {
        addButton(product).click();
    }

    /** 从购物车移除指定商品。页面上要已经有移除按钮。 */
    public void remove(String product) {
        ui.css("[data-test='remove-" + product + "']").click();
    }

    /** 打开右上角购物车。 */
    public void openCart() {
        ui.css("[data-test='shopping-cart-link']").click();
    }

    /** 购物车角标。没有商品时这个元素不存在。 */
    public Element badge() {
        return ui.css("[data-test='shopping-cart-badge']");
    }

    /** 按价格从低到高排序。 */
    public void sortByPriceLowToHigh() {
        ui.css("[data-test='product-sort-container']").selectByVisibleText("Price (low to high)");
    }

    /** 第 index 件商品的名称，从 0 开始。 */
    public String itemName(int index) {
        return ui.css("[data-test='inventory-item-name']").nth(index).text();
    }

    /** 点击页脚外链并切到新标签。 */
    public WebDriver openTwitter() {
        return ui.css("a[href*='twitter.com'], a[href*='x.com']").openTab();
    }

    /** 打开侧边菜单并退出登录。 */
    public void logout() {
        ui.css("#react-burger-menu-btn").click();
        ui.css("[data-test='logout-sidebar-link']").click();
    }
}
