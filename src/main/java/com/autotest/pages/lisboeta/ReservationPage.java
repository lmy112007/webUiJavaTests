package com.autotest.pages.lisboeta;

import com.autotest.common.config.DataLoader;
import com.autotest.pages.BasePage;
import com.autotest.pages.Element;

import java.time.Duration;

/** 澳门葡京人酒店预订页。 */
public class ReservationPage {

    private final BasePage ui = new BasePage();

    /** 打开预订页。页面较慢，最多等 180 秒。 */
    public void open() {
        ui.open(DataLoader.read("urls.properties", "lisboeta"), Duration.ofSeconds(180));
    }

    /** 页面上的日期选择框。 */
    public Element dateBox() {
        return ui.css(".ant-picker").first();
    }

    /** 等加载层消失后打开日期面板。 */
    public void openCalendar() {
        ui.css("div[class*='loadContain']").waitHidden();
        dateBox().click();
        ui.emptyButtons().nth(2).click();
    }

    /** 第 index 个带价格的可选日期，从 0 开始。先调用 openCalendar。 */
    public Element pricedCell(int index) {
        return ui.xpath("("
                + "//td[contains(@class,'ant-picker-cell')"
                + " and not(contains(@class,'ant-picker-cell-disabled'))"
                + " and string-length(translate(normalize-space(.), '0123456789', ''))"
                + " < string-length(normalize-space(.))]"
                + " | //*[@role='gridcell'"
                + " and not(contains(@class,'ant-picker-cell-disabled'))"
                + " and string-length(translate(normalize-space(.), '0123456789', ''))"
                + " < string-length(normalize-space(.))]"
                + ")").nth(index);
    }

    /** 日期框里的值。0 是入住，1 是离店。 */
    public String dateValue(int index) {
        return dateBox().locator("input").nth(index).inputValue();
    }

    /** 点日历上的「立即预订」。 */
    public void bookFromCalendar() {
        ui.byButton("立即预订").first().click();
    }

    /** 房型列表里的「立即预订」，不是日历上那个。 */
    public Element roomBookButton() {
        return ui.byButton("立即预订").nth(1);
    }

    /** 关掉预订途中弹出的登录层。 */
    public void closeLogin() {
        ui.byButton("预 订").first().click();
        ui.css(".anticon.anticon-close-circle > svg").first().click();
    }

    /** 第一位客人的信息表单。 */
    public Element guestForm() {
        return ui.css("#gusetInfo0");
    }

    /** 填写客人姓名、邮箱和手机。称谓、区号和到达时间按页面固定选项选择。 */
    public void fillGuest(String surname, String givenName, String email, String phone) {
        guestForm().locator("xpath=.//*[contains(normalize-space(.),'女士')]").first().click();
        ui.byExactText("先生").click();
        ui.byTextbox("* 姓（拼音）").fill(surname);
        ui.byTextbox("* 名（拼音）").fill(givenName);
        ui.byTextbox("* 电子邮箱").fill(email);
        ui.css("#gusetInfo0_phoneArea").click();
        ui.byText("China - 中国大陆 (+86)").click();
        ui.css("#gusetInfo0_phoneNumber").locator("input").fill(phone);
        ui.byExactText("澳门").click();
        ui.byExactText("中国").click();
        ui.byTextbox("预计到达时间").click();
        ui.byExactText("11").click();
        ui.byButton("确 定").click();
        ui.css("#gusetInfo0").locator("xpath=.//*[normalize-space(.)='中国']").first().click();
        ui.byExactText("澳门").click();
        ui.css("textarea").fill("特殊要求");
    }

    /** 读回已填写的姓。 */
    public String surname() {
        return ui.byTextbox("* 姓（拼音）").inputValue();
    }

    /** 读回已填写的名。 */
    public String givenName() {
        return ui.byTextbox("* 名（拼音）").inputValue();
    }

    /** 读回已填写的邮箱。 */
    public String email() {
        return ui.byTextbox("* 电子邮箱").inputValue();
    }

    /** 勾选协议并继续结账。 */
    public void acceptAndContinue() {
        ui.css(".acceptAgreementIconBox___2JBMV").click();
        ui.byButton("继续结帐").click();
    }

    /** 「前往完成支付」按钮。 */
    public Element payButton() {
        return ui.byButton("前往完成支付");
    }
}
