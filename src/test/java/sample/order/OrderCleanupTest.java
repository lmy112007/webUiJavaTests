package sample.order;

import com.autotest.common.checks.OrderAssert;
import com.autotest.common.config.DataLoader;
import com.autotest.common.db.Cleanup;
import com.autotest.common.db.DbClient;
import com.autotest.common.db.Orders;
import com.autotest.common.report.AllureStep;
import com.autotest.common.runtime.DbTestBase;
import com.autotest.common.runtime.UiTestBase;
import com.autotest.pages.lisboeta.PayPage;
import com.autotest.pages.lisboeta.ReservationPage;
import io.qameta.allure.Allure;
import io.qameta.allure.Description;
import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import lombok.extern.slf4j.Slf4j;
import org.testng.annotations.Test;

import java.util.UUID;

import static com.autotest.common.asserts.ui.UiAssert.assertContains;
import static com.autotest.common.asserts.ui.UiAssert.assertEqual;
import static com.autotest.common.asserts.ui.UiAssert.assertVisible;

@Slf4j
public class OrderCleanupTest {

    @Feature("订单")
    public static class InsertOrder extends DbTestBase {

        @Test(groups = {"smoke", "db"})
        @Story("清理本次数据")
        @Severity(SeverityLevel.NORMAL)
        @Description("插入一条本次专用的已支付订单并核对，用例结束时按订单号删除。删除影响 0 行也算完成。")
        public void insertThenDeleteOrder() {
            AllureStep.title("写入本次订单后由清理删除");
            Allure.parameter("数据", "本次订单");
            log.info("用例数据 {}", "本次订单");
            String orderNo = "DEMO" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
            Cleanup.current().delete(db -> new Orders(db).deleteByOrderNo(orderNo));
            try (DbClient client = DbClient.open()) {
                AllureStep.run("写入本次订单", () -> new Orders(client).insertPaid(orderNo));
                AllureStep.run("核对刚写入的订单", () -> new OrderAssert().paidOrder(orderNo));
            }
        }
    }

    @Feature("澳门葡京人酒店预定")
    public static class Hotel extends UiTestBase {

        @Test(groups = {"ui"})
        @Story("酒店预定")
        @Severity(SeverityLevel.NORMAL)
        @Description("进入到澳门葡京人酒店预定页面")
        public void hotelReservation() {
            AllureStep.title("操作步骤demo");
            Allure.parameter("数据", "预定酒店测试用例");
            log.info("用例数据 {}", "预定酒店测试用例");
            ReservationPage hotel = new ReservationPage();
            AllureStep.run("步骤1：打开澳门葡京人酒店预定页面", hotel::open);
            AllureStep.run("步骤2：选择日期", () -> {
                assertVisible(hotel.dateBox(), "日期选择框");
                hotel.openCalendar();
                var checkIn = hotel.pricedCell(0);
                assertPrice(checkIn.text(), "入住日房价");
                checkIn.click();
                var checkOut = hotel.pricedCell(3);
                assertPrice(checkOut.text(), "离店日房价");
                checkOut.click();
                String checkInDate = hotel.dateValue(0);
                String checkOutDate = hotel.dateValue(1);
                assertEqual(checkInDate.isBlank(), false, "入住日期已写入");
                assertEqual(checkOutDate.isBlank(), false, "离店日期已写入");
                assertEqual(checkInDate.equals(checkOutDate), false, "入住和离店不是同一天");
                hotel.bookFromCalendar();
            });
            AllureStep.run("步骤3：选择房价及房型", () -> {
                var bookRoom = hotel.roomBookButton();
                assertVisible(bookRoom, "房型页的立即预订");
                bookRoom.click();
                hotel.closeLogin();
            });
            AllureStep.run("步骤4：客人信息和付款详情", () -> {
                assertVisible(hotel.guestForm(), "客人信息");
                String surname = DataLoader.read("contact.properties", "surname");
                String givenName = DataLoader.read("contact.properties", "givenName");
                String email = DataLoader.read("contact.properties", "email");
                String phone = DataLoader.read("contact.properties", "phone");
                hotel.fillGuest(surname, givenName, email, phone);
                assertEqual(hotel.surname(), surname, "姓（拼音）");
                assertEqual(hotel.givenName(), givenName, "名（拼音）");
                assertEqual(hotel.email(), email, "电子邮箱");
                hotel.acceptAndContinue();
            });
            AllureStep.run("步骤5：确认支付", () -> {
                var payButton = hotel.payButton();
                assertVisible(payButton, "前往完成支付");
                payButton.openTab();
                PayPage pay = new PayPage();
                assertContains(pay.url(), "aas.bocmacau.com", "支付页地址");
                assertVisible(pay.orderLabel(), "商户订单号");
                String orderNo = pay.orderNo();
                assertEqual(orderNo.chars().allMatch(Character::isDigit), true, "商户订单号");
                assertContains(pay.amountText(), "訂單金額", "支付页订单金额");
                log.info("订单号 {}", orderNo);
            });
        }
    }

    private static void assertPrice(String actual, String desc) {
        if (actual == null || !actual.matches(".*\\d.*")) {
            throw new AssertionError(desc + " 没有价格: 实际=" + actual);
        }
    }
}
