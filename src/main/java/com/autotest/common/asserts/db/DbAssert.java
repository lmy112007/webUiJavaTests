package com.autotest.common.asserts.db;

import lombok.extern.slf4j.Slf4j;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 只核 Map 里写出的列。notNull 表示必须有值，null 表示必须为空。
 */
@Slf4j
public final class DbAssert {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 禁止从外部 new。 */
    private DbAssert() {
    }

    /** 只核 expected 里的列。desc 写入日志和失败信息。 */
    public static void assertRowMatches(Map<String, Object> row, Map<String, Object> expected, String desc) {
        log.info("断言{} 预期={}", desc, expected);
        if (row == null || row.isEmpty()) {
            throw new AssertionError(desc + " 未查到记录");
        }
        List<String> mismatches = new ArrayList<>();
        for (Map.Entry<String, Object> entry : expected.entrySet()) {
            Object got = row.get(entry.getKey());
            log.info("核对{} 预期={} 实际={}", entry.getKey(), entry.getValue(), got);
            if (!matches(got, entry.getValue())) {
                mismatches.add(entry.getKey() + ": 预期=" + entry.getValue() + " 实际=" + got);
            }
        }
        if (!mismatches.isEmpty()) {
            throw new AssertionError(String.join("; ", mismatches));
        }
        log.info("字段一致 keys={}", expected.keySet());
    }

    /** 比较一列。notNull 表示不能空，null 表示必须空，数字按数值比。 */
    private static boolean matches(Object got, Object expect) {
        if ("notNull".equals(expect)) {
            return got != null && !String.valueOf(got).isBlank();
        }
        if ("null".equals(expect)) {
            return got == null || String.valueOf(got).isBlank();
        }
        if (got instanceof BigDecimal decimal) {
            return decimal.compareTo(new BigDecimal(String.valueOf(expect))) == 0;
        }
        if (got instanceof Number && isNumber(expect)) {
            return new BigDecimal(got.toString()).compareTo(new BigDecimal(String.valueOf(expect))) == 0;
        }
        if (got instanceof LocalDateTime time && expect instanceof String text) {
            return TIME.format(time).equals(text);
        }
        return got == null ? expect == null : String.valueOf(got).equals(String.valueOf(expect));
    }

    /** 预期值是数字或可以解析成数字的字符串。 */
    private static boolean isNumber(Object expect) {
        if (expect instanceof Number) {
            return true;
        }
        if (!(expect instanceof String text) || text.isBlank()) {
            return false;
        }
        try {
            new BigDecimal(text);
            return true;
        } catch (NumberFormatException ex) {
            return false;
        }
    }
}
