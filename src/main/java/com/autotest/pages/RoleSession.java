package com.autotest.pages;

import com.autotest.common.config.DataLoader;
import com.autotest.common.config.Settings;
import com.autotest.common.driver.DriverHolder;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.openqa.selenium.Cookie;
import org.openqa.selenium.WebDriver;
import lombok.extern.slf4j.Slf4j;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Date;

/**
 * 按角色保存 Chrome Cookie。恢复前必须先打开该站域名。
 */
@Slf4j
public final class RoleSession {
    private static final ObjectMapper JSON = new ObjectMapper();

    /** 禁止从外部 new。 */
    private RoleSession() {
    }

    /** 从 accounts.properties 读 roleUser0 和 rolePassword0。role 例：roleStandard。 */
    public static String[] roleAccount(String role) {
        return new String[]{
                DataLoader.read("accounts.properties", role + "User0"),
                DataLoader.read("accounts.properties", role + "Password0")
        };
    }

    /** 先打开 origin，再恢复该角色的 Cookie。没有可用登录态时执行 login 并保存。 */
    public static void enter(String role, String origin, Runnable login) {
        WebDriver driver = DriverHolder.get();
        Path path = Settings.root().resolve(".auth").resolve("chrome").resolve("gw0").resolve(role + ".json");
        JsonNode cookies = usableCookies(readCookies(path));
        if (cookies.isEmpty()) {
            log.info("登录态不可用，重新登录 role={}", role);
            login.run();
            save(driver, path);
            log.info("已保存登录态 role={}", role);
            return;
        }
        driver.get(origin);
        int added = 0;
        for (JsonNode cookie : cookies) {
            try {
                driver.manage().addCookie(toCookie(cookie));
                added++;
            } catch (RuntimeException ex) {
                log.info("写入 Cookie 失败 name={} 原因={}", cookie.path("name").asText(), ex.getMessage());
            }
        }
        driver.navigate().refresh();
        if (added == 0 || !kept(driver, cookies)) {
            log.info("登录态失效，重新登录 role={}", role);
            login.run();
            save(driver, path);
            log.info("已保存登录态 role={}", role);
            return;
        }
        log.info("已恢复登录态 role={}", role);
    }

    /** 去掉已经过期的 Cookie。文件损坏或为空时返回空数组。 */
    private static JsonNode usableCookies(JsonNode cookies) {
        ArrayNode usable = JsonNodeFactory.instance.arrayNode();
        if (cookies == null || !cookies.isArray()) {
            return usable;
        }
        long now = System.currentTimeMillis() / 1000;
        for (JsonNode cookie : cookies) {
            long expiry = cookie.path("expiry").asLong(-1);
            if (expiry > 0 && expiry <= now) {
                log.info("登录态已过期 name={} expiry={}", cookie.path("name").asText(), expiry);
                continue;
            }
            usable.add(cookie);
        }
        return usable;
    }

    /** 把保存的 JSON 转成 Selenium Cookie。 */
    private static Cookie toCookie(JsonNode cookie) {
        Cookie.Builder builder = new Cookie.Builder(cookie.path("name").asText(), cookie.path("value").asText())
                .path(cookie.path("path").asText("/"))
                .isSecure(cookie.path("secure").asBoolean(false))
                .isHttpOnly(cookie.path("httpOnly").asBoolean(false));
        if (cookie.hasNonNull("domain") && !cookie.path("domain").asText().isBlank()) {
            builder.domain(cookie.path("domain").asText());
        }
        long expiry = cookie.path("expiry").asLong(-1);
        if (expiry > 0) {
            builder.expiresOn(new Date(expiry * 1000));
        }
        return builder.build();
    }

    /** 浏览器里还留着其中任意一个 Cookie，说明恢复生效。 */
    private static boolean kept(WebDriver driver, JsonNode cookies) {
        for (JsonNode cookie : cookies) {
            if (driver.manage().getCookieNamed(cookie.path("name").asText()) != null) {
                return true;
            }
        }
        return false;
    }

    /** 读取 .auth 里的 cookies。文件不存在或读失败时返回 null。 */
    private static JsonNode readCookies(Path path) {
        if (!Files.isRegularFile(path)) {
            return null;
        }
        try {
            JsonNode root = JSON.readTree(path.toFile());
            return root.path("cookies");
        } catch (Exception ex) {
            log.info("登录态不可用，重新登录 原因={}", ex.getMessage());
            return null;
        }
    }

    /** 把当前浏览器的 Cookie 写成 JSON。目录不存在时会创建。 */
    private static void save(WebDriver driver, Path path) {
        try {
            Files.createDirectories(path.getParent());
            ArrayNode cookies = JSON.createArrayNode();
            for (Cookie cookie : driver.manage().getCookies()) {
                ObjectNode node = cookies.addObject();
                node.put("name", cookie.getName());
                node.put("value", cookie.getValue());
                node.put("domain", cookie.getDomain() == null ? "" : cookie.getDomain());
                node.put("path", cookie.getPath() == null ? "/" : cookie.getPath());
                node.put("secure", cookie.isSecure());
                node.put("httpOnly", cookie.isHttpOnly());
                Date expiry = cookie.getExpiry();
                node.put("expiry", expiry == null ? -1 : expiry.getTime() / 1000);
            }
            ObjectNode root = JSON.createObjectNode();
            root.set("cookies", cookies);
            JSON.writerWithDefaultPrettyPrinter().writeValue(path.toFile(), root);
        } catch (Exception ex) {
            throw new IllegalStateException("保存登录态失败 " + path, ex);
        }
    }
}
