package com.autotest.common.report;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 本条用例允许出现的已知控制台错误或脚本异常。只匹配原文中的一段。
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface GuardIgnore {
    /** 控制台 error 原文里包含这段则忽略。 */
    String[] console() default {};

    /** 脚本异常原文里包含这段则忽略。 */
    String[] script() default {};
}
