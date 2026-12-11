package ru.hackathon.common.config;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

public final class AppConfig {

    private final Properties properties = new Properties();

    public AppConfig() {
        try (InputStream input = AppConfig.class
                .getClassLoader()
                .getResourceAsStream("application.properties")) {

            if (input == null) {
                throw new IllegalStateException(
                        "application.properties not found"
                );
            }

            properties.load(input);

        } catch (IOException e) {
            throw new IllegalStateException(
                    "Failed to load application configuration", e
            );
        }
    }

    public String get(String key) {
        String envKey = key.toUpperCase()
                .replace('.', '_')
                .replace('-', '_');

        String envValue = System.getenv(envKey);

        if (envValue != null) {
            return envValue;
        }

        String value = properties.getProperty(key);

        if (value == null) {
            throw new IllegalArgumentException(
                    "Missing configuration property: " + key
            );
        }

        return value;
    }

    public int getInt(String key) {
        return Integer.parseInt(get(key));
    }

    public long getLong(String key) {
        return Long.parseLong(get(key));
    }
}
