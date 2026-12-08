package com.autotest.common.checks;

import com.autotest.common.asserts.db.DbAssert;
import com.autotest.common.db.DbClient;
import com.autotest.common.db.Orders;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 核对 mysql.orders 里的已支付订单。
 */
public final class OrderAssert {

    /** 演示用的固定订单号。 */
    public static final String DEMO_ORDER_NO = "ON20261017001";

    /** 按订单号查询。状态必须是 paid，金额和支付时间不能空。 */
    public void paidOrder(String orderNo) {
        try (DbClient client = DbClient.open()) {
            Map<String, Object> row = new Orders(client).getByOrderNo(orderNo);
            Map<String, Object> expected = new LinkedHashMap<>();
            expected.put("id", "notNull");
            expected.put("order_no", orderNo);
            expected.put("user_id", 1001);
            expected.put("username", "tester_a");
            expected.put("item_name", "notNull");
            expected.put("amount", "notNull");
            expected.put("status", "paid");
            expected.put("pay_time", "notNull");
            DbAssert.assertRowMatches(row, expected, "已支付订单");
        }
    }
}
