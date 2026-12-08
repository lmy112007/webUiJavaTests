package com.autotest.pages.saucedemo;

import com.autotest.pages.BasePage;
import com.autotest.pages.Element;

/** SauceDemo 结算。从购物车页调用 start。 */
public class CheckoutPage {

    private final BasePage ui = new BasePage();

    /** 在购物车页点击结算。 */
    public void start() {
        ui.css("[data-test='checkout']").click();
    }

    /** 信息页上的继续按钮。信息不完整时点它会出提示。 */
    public Element continueButton() {
        return ui.css("[data-test='continue']");
    }

    /** 填写名、姓和邮编。空字符串表示这一项留空。 */
    public void fillInfo(String firstName, String lastName, String postalCode) {
        ui.css("[data-test='firstName']").fill(firstName);
        ui.css("[data-test='lastName']").fill(lastName);
        ui.css("[data-test='postalCode']").fill(postalCode);
    }

    /** 提交当前填写的结算信息。 */
    public void clickContinue() {
        continueButton().click();
    }

    /** 在核对页完成下单。 */
    public void finish() {
        ui.css("[data-test='finish']").click();
    }

    /** 下单完成页的标题文字。 */
    public String completeHeader() {
        return ui.css("[data-test='complete-header']").text();
    }

    /** 从完成页回到商品列表。 */
    public void backToProducts() {
        ui.css("[data-test='back-to-products']").click();
    }
}
