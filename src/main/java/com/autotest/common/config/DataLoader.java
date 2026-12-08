package com.autotest.common.config;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * 读取 testdata。项目根目录下的同名文件优先，便于本机账号不进仓库。
 */
public final class DataLoader {

    /** 禁止从外部 new。 */
    private DataLoader() {
    }

    /** 按文件名和键读取。缺键或值为空时抛异常。本机 testdata 优先于 resources。 */
    public static String read(String fileName, String key) {
        Properties properties = load(fileName);
        String value = properties.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("testdata/" + fileName + " 缺少 " + key);
        }
        return value.trim();
    }

    /** 上传文件放在 src/main/resources/testdata/upload。返回绝对路径。 */
    public static Path uploadFile(String fileName) {
        Path path = Settings.root().resolve("src/main/resources/testdata/upload").resolve(fileName);
        if (!Files.isRegularFile(path)) {
            throw new IllegalStateException("缺少上传文件 " + path);
        }
        return path.toAbsolutePath();
    }

    /** 先读项目根目录 testdata，没有再读 classpath 里的同名文件。 */
    private static Properties load(String fileName) {
        Properties properties = new Properties();
        Path local = Settings.root().resolve("testdata").resolve(fileName);
        try {
            if (Files.isRegularFile(local)) {
                try (Reader reader = Files.newBufferedReader(local, StandardCharsets.UTF_8)) {
                    properties.load(reader);
                }
                return properties;
            }
            String resource = "testdata/" + fileName;
            try (InputStream input = DataLoader.class.getClassLoader().getResourceAsStream(resource)) {
                if (input == null) {
                    throw new IllegalStateException("缺少数据文件 testdata/" + fileName);
                }
                try (Reader reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
                    properties.load(reader);
                }
            }
            return properties;
        } catch (IOException ex) {
            throw new IllegalStateException("读取 testdata/" + fileName + " 失败", ex);
        }
    }
}
