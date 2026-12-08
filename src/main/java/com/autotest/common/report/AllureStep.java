package com.autotest.common.report;

import io.qameta.allure.Allure;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;

/**
 * 报告里的步骤。用例用 title 起名，用 run 包住一段操作。
 */
@Slf4j
public final class AllureStep {

    /** 禁止从外部 new。 */
    private AllureStep() {
    }

    /** 报告中的用例标题。写在测试方法开头。 */
    public static void title(String name) {
        Allure.getLifecycle().updateTestCase(result -> result.setName(name));
    }

    /** 步骤名进入报告和日志。这一步失败时，日志停在该步骤。 */
    public static void run(String name, Runnable action) {
        String previous = MDC.get("step");
        MDC.put("step", "[" + name + "] ");
        log.info("进入步骤");
        Allure.step(name, () -> {
            action.run();
            PageGuard.checkLayout(name);
        });
        if (previous == null) {
            MDC.remove("step");
        } else {
            MDC.put("step", previous);
        }
    }
}
