package com.autotest.common.db;

import org.testng.ISuite;
import org.testng.ISuiteListener;

/**
 * 整套用例结束后关闭数据库连接池。已在 testng.xml 里注册。
 */
public final class DbPoolCloser implements ISuiteListener {

    /** TestNG 套件结束时关闭连接池。 */
    @Override
    public void onFinish(ISuite suite) {
        DbClient.closePool();
    }
}
