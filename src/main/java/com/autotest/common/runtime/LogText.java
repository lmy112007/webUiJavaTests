package com.autotest.common.runtime;

import org.slf4j.Logger;
import org.testng.ITestResult;

import java.lang.reflect.Method;

/**
 * 失败日志只保留第一行原因。完整堆栈交给 DEBUG。
 */
public final class LogText {
    private static final int LIMIT = 300;

    /** 禁止从外部 new。 */
    private LogText() {
    }

    /** 日志里的用例名：类名.方法名。有数据行时带上第一列，密码类文字打成 ***。 */
    public static String caseLabel(Method method, ITestResult result) {
        String name = method.getDeclaringClass().getSimpleName() + "." + method.getName();
        if (result == null || result.getParameters() == null || result.getParameters().length == 0) {
            return name;
        }
        Object first = result.getParameters()[0];
        if (!(first instanceof String text) || text.isBlank()) {
            return name;
        }
        return name + " " + mask(text);
    }

    /** 取最底层原因的第一行，并截断到 300 字。 */
    public static String brief(Throwable error) {
        if (error == null) {
            return "";
        }
        Throwable current = error;
        while (current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
        }
        String message = current.getMessage();
        if (message == null || message.isBlank()) {
            message = error.getMessage();
        }
        if (message == null || message.isBlank()) {
            return error.getClass().getSimpleName();
        }
        int newline = message.indexOf('\n');
        if (newline < 0) {
            newline = message.indexOf('\r');
        }
        String first = newline >= 0 ? message.substring(0, newline) : message;
        first = first.trim();
        if (first.length() > LIMIT) {
            return first.substring(0, LIMIT);
        }
        return first;
    }

    /** 用例结束时写「通过」或「失败」。完整堆栈只在 DEBUG 输出。 */
    public static void finish(Logger log, Throwable failure) {
        if (failure == null) {
            log.info("用例结束 通过");
            return;
        }
        log.error("用例结束 失败 原因={}", brief(failure));
        log.debug("用例失败详情", failure);
    }

    /** 文本里含 password、secret、token、webhook 时改成 ***。 */
    private static String mask(String text) {
        if (text.matches("(?i).*(password|secret|token|webhook).*")) {
            return "***";
        }
        return text;
    }
}
