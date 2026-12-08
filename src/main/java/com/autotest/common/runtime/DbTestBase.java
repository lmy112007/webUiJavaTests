package com.autotest.common.runtime;

import com.autotest.common.config.Settings;
import com.autotest.common.db.Cleanup;
import com.autotest.common.report.FailureEvidence;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.testng.ITestResult;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;

import java.lang.reflect.Method;

/**
 * 数据库用例基类。不打开浏览器。
 * 结束时执行本条用例在 Cleanup 里登记的删除。
 */
@Slf4j
public abstract class DbTestBase {

    static {
        Settings.get();
    }

    /** 每条用例开始：清掉上次的删除登记，并写上用例名。 */
    @BeforeMethod(alwaysRun = true)
    public void prepare(Method method, ITestResult result) {
        Cleanup.reset();
        MDC.put("case", "[" + LogText.caseLabel(method, result) + "] ");
        MDC.remove("step");
        log.info("用例开始");
    }

    /** 用例结束：执行登记的删除。用例或删除失败时，把最后一次 SQL 写回该用例。 */
    @AfterMethod(alwaysRun = true)
    public void finish(ITestResult result) {
        Throwable failure = result.getThrowable();
        try {
            Cleanup.current().run();
        } catch (RuntimeException ex) {
            if (failure == null) {
                failure = ex;
            }
            throw ex;
        } finally {
            if (failure != null && result.getStatus() != ITestResult.SKIP) {
                FailureEvidence.attach(result);
            }
            LogText.finish(log, failure);
            MDC.clear();
        }
    }
}
