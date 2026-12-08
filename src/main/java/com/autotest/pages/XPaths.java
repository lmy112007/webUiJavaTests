package com.autotest.pages;

/**
 * 拼常用 XPath。页面里优先用 BasePage 的 byText、byButton、byTextbox。
 */
public final class XPaths {

    /** 禁止从外部 new。 */
    private XPaths() {
    }

    /** 把文本放进 XPath 引号。含单引号时改成 concat。 */
    public static String quote(String value) {
        if (!value.contains("'")) {
            return "'" + value + "'";
        }
        return "concat('" + value.replace("'", "', \"'\", '") + "')";
    }

    /** 匹配文字的最内层元素。exact 为 true 时必须完全相同。 */
    public static String innermost(String text, boolean exact) {
        String condition = exact
                ? "normalize-space(.)=" + quote(text)
                : "contains(normalize-space(.)," + quote(text) + ")";
        return "(//*[" + condition + " and not(.//*[" + condition + "])])";
    }

    /** 按钮文字包含 name 的 button 或 role=button。 */
    static String button(String name) {
        String quoted = quote(name);
        return "(//button[contains(normalize-space(.)," + quoted + ")]"
                + " | //*[@role='button' and contains(normalize-space(.)," + quoted + ")])";
    }

    /** 按 placeholder、aria-label 或左侧标签找输入框。名称里的 * 会去掉。 */
    static String textbox(String name) {
        String plain = name.replace("*", "").trim();
        String quoted = quote(plain);
        return "("
                + "//input[contains(@aria-label," + quoted + ") or contains(@placeholder," + quoted + ")]"
                + " | //textarea[contains(@aria-label," + quoted + ") or contains(@placeholder," + quoted + ")]"
                + " | //label[contains(normalize-space(.)," + quoted + ")]/following::input[1]"
                + ")";
    }

    /** 表格或日历单元格。description 用来匹配 aria-label 或 title。 */
    static String cell(String name, String description) {
        String quotedName = quote(name);
        String descriptionClause = description == null || description.isBlank()
                ? ""
                : " or contains(@aria-label," + quote(description) + ") or contains(@title," + quote(description) + ")";
        return "(//td[contains(normalize-space(.)," + quotedName + ")" + descriptionClause + "]"
                + " | //*[@role='gridcell' and (contains(normalize-space(.)," + quotedName + ")" + descriptionClause + ")])";
    }
}
