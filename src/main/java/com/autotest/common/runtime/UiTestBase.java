package com.autotest.common.runtime;

import com.autotest.common.config.Settings;
import com.autotest.common.db.Cleanup;
import com.autotest.common.driver.DriverFactory;
import com.autotest.common.driver.DriverHolder;
import com.autotest.common.report.FailureEvidence;
import com.autotest.common.report.PageGuard;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.testng.ITestResult;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;

import java.lang.reflect.Method;

/**
 * 界面用例基类。用例类继承它即可。
 * 每条用例单独打开 Chrome，结束时关闭；失败时截图。通过后再做页面巡检。
 */
@Slf4j
public abstract class UiTestBase {

    static {
        Settings.get();
    }

    /** 每条用例开始：清掉上次的删除登记，打开 Chrome，并开始页面巡检。 */
    @BeforeMethod(alwaysRun = true)
    public void openBrowser(Method method, ITestResult result) {
        Cleanup.reset();
        MDC.put("case", "[" + LogText.caseLabel(method, result) + "] ");
        MDC.remove("step");
        log.info("用例开始");
        DriverHolder.set(DriverFactory.create(Settings.get()));
        PageGuard.start(DriverHolder.get());
        PageGuard.applyIgnore(method);
    }

    /** 用例结束：通过则巡检并写回巡检记录；失败则把截图写回该用例。跳过的用例不截图。然后删数据和关浏览器。 */
    @AfterMethod(alwaysRun = true)
    public void closeBrowser(ITestResult result) {
        Throwable failure = result.getThrowable();
        try {
            if (passed(result)) {
                PageGuard.assertClean();
                PageGuard.attachNotes(result);
            } else if (result.getStatus() != ITestResult.SKIP) {
                FailureEvidence.attach(result);
            }
        } catch (AssertionError ex) {
            failure = ex;
            FailureEvidence.attach(result);
            FailureEvidence.markFailed(result, ex);
            throw ex;
        } finally {
            try {
                Cleanup.current().run();
            } catch (RuntimeException ex) {
                if (failure == null) {
                    failure = ex;
                }
                throw ex;
            } finally {
                PageGuard.stop();
                DriverHolder.quit();
                LogText.finish(log, failure);
                MDC.clear();
            }
        }
    }

    /** TestNG 标为成功且没有异常，才算通过。 */
    private static boolean passed(ITestResult result) {
        return result.getStatus() == ITestResult.SUCCESS && result.getThrowable() == null;
    }
}
