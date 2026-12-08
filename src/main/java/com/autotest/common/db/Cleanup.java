package com.autotest.common.db;

import com.autotest.common.runtime.LogText;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * 用例结束时删除本次登记的记录。没有写入时删除影响 0 行，不另报错。
 */
@Slf4j
public final class Cleanup {
    private static final ThreadLocal<Cleanup> CURRENT = ThreadLocal.withInitial(Cleanup::new);

    private final List<Consumer<DbClient>> jobs = new ArrayList<>();

    /** 当前用例的清理器。用例里写 Cleanup.current().delete(...)。 */
    public static Cleanup current() {
        return CURRENT.get();
    }

    /** 用例开始前清空上次登记的删除，避免串到下一条。 */
    public static void reset() {
        CURRENT.set(new Cleanup());
    }

    /** 登记一条删除。用例结束时按登记的反序执行。 */
    public void delete(Consumer<DbClient> action) {
        jobs.add(action);
    }

    /** 按登记的反序执行删除。没有登记时直接返回。 */
    public void run() {
        if (jobs.isEmpty()) {
            return;
        }
        try (DbClient client = DbClient.open()) {
            for (int i = jobs.size() - 1; i >= 0; i--) {
                jobs.get(i).accept(client);
            }
        } catch (RuntimeException ex) {
            log.error("清理数据失败 原因={}", LogText.brief(ex));
            log.debug("清理数据失败详情", ex);
            throw ex;
        }
    }
}
