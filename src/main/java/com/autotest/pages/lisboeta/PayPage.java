package com.autotest.pages.lisboeta;

import com.autotest.pages.BasePage;
import com.autotest.pages.Element;

/** 葡京人支付页。用来读取订单号和金额。 */
public class PayPage {

    private final BasePage ui = new BasePage();

    /** 当前支付页地址。 */
    public String url() {
        return ui.url();
    }

    /** 「商戶訂單號」这几个字所在的元素。 */
    public Element orderLabel() {
        return ui.byText("商戶訂單號：");
    }

    /** 「商戶訂單號」旁边的文字。 */
    public String orderNo() {
        return orderLabel().locator("xpath=following-sibling::*").text().trim();
    }

    /** 「訂單金額」及其旁边的文字。 */
    public String amountText() {
        return ui.byText("訂單金額").text();
    }
}
