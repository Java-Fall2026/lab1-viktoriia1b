package ua.conference.config;

import java.io.IOException;
import java.io.InputStream;
import java.util.Objects;
import java.util.Properties;

public final class AppConfig {
    private final Properties properties;

    public AppConfig() throws IOException {
        this.properties = new Properties();
        try (InputStream input = AppConfig.class.getClassLoader().getResourceAsStream("app.properties")) {
            if (input == null) {
                throw new IOException("Classpath configuration app.properties was not found");
            }
            properties.load(input);
        }
    }

    public String getRequiredProperty(String key) {
        Objects.requireNonNull(key, "Property key must not be null");
        String value = properties.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Required configuration property is missing: " + key);
        }
        return value.trim();
    }
}
