package com.autotest.common.db;

import lombok.extern.slf4j.Slf4j;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 订单查询。表名与 Python 工程一致，写在 mysql.orders。
 */
@Slf4j
public final class Orders {

    private final DbClient db;

    /** 使用调用方已经打开的连接。 */
    public Orders(DbClient db) {
        this.db = db;
    }

    /** 按订单号查一行。没有记录返回 null。 */
    public Map<String, Object> getByOrderNo(String orderNo) {
        return db.fetchOne("SELECT * FROM mysql.orders WHERE order_no = :order_no", Map.of("order_no", orderNo));
    }

    /** 按订单号删除，返回影响行数。清理时用它。 */
    public int deleteByOrderNo(String orderNo) {
        int affected = db.execute("DELETE FROM mysql.orders WHERE order_no = :order_no", Map.of("order_no", orderNo));
        log.info("删除订单 order_no={} 影响行数={}", orderNo, affected);
        return affected;
    }

    /** 写入一条已支付演示订单。结束前用 Cleanup 登记删除。 */
    public void insertPaid(String orderNo) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("order_no", orderNo);
        params.put("user_id", 1001);
        params.put("username", "tester_a");
        params.put("item_name", "演示商品");
        params.put("amount", "1.00");
        params.put("status", "paid");
        int affected = db.execute(
                "INSERT INTO mysql.orders (order_no, user_id, username, item_name, amount, status, pay_time) "
                        + "VALUES (:order_no, :user_id, :username, :item_name, :amount, :status, NOW())",
                params);
        log.info("写入订单 order_no={} 影响行数={}", orderNo, affected);
    }
}
