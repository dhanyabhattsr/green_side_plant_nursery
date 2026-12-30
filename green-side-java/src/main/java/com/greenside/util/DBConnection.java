package com.greenside.util;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Centralized JDBC connection utility for MySQL.
 * Loads defaults from src/main/resources/db.properties and allows overrides
 * via environment variables (DB_URL, DB_USER, DB_PASSWORD).
 */
public final class DBConnection {

    private static final String PROPERTIES_FILE = "db.properties";
    private static final String MYSQL_DRIVER = "com.mysql.cj.jdbc.Driver";
    private static final Properties PROPERTIES = new Properties();

    static {
        try (InputStream input = DBConnection.class.getClassLoader().getResourceAsStream(PROPERTIES_FILE)) {
            if (input == null) {
                throw new ExceptionInInitializerError(
                        "Configuration file '" + PROPERTIES_FILE + "' not found on the classpath.");
            }
            PROPERTIES.load(input);
        } catch (IOException e) {
            throw new ExceptionInInitializerError("Failed to load '" + PROPERTIES_FILE + "': " + e.getMessage());
        }

        try {
            Class.forName(MYSQL_DRIVER);
        } catch (ClassNotFoundException e) {
            throw new ExceptionInInitializerError("MySQL JDBC Driver not found: " + e.getMessage());
        }
    }

    private DBConnection() {
        // Utility class
    }

    /**
     * Opens and returns a new JDBC Connection to MySQL.
     * Callers must close the connection (prefer try-with-resources).
     */
    public static Connection getConnection() throws SQLException {
        String url = getConfigValue("DB_URL", "db.url");
        String username = getConfigValue("DB_USER", "db.username");
        String password = getConfigValue("DB_PASSWORD", "db.password");

        if (ValidationUtil.isBlank(url) || ValidationUtil.isBlank(username)) {
            throw new SQLException("Database URL or username is missing in " + PROPERTIES_FILE);
        }

        return DriverManager.getConnection(url, username, password == null ? "" : password);
    }

    /**
     * Reads a configuration property with environment-variable override.
     */
    public static String getConfigValue(String envKey, String propertyKey) {
        String envValue = System.getenv(envKey);
        if (envValue != null && !envValue.isBlank()) {
            return envValue.trim();
        }
        String propValue = PROPERTIES.getProperty(propertyKey);
        return propValue == null ? null : propValue.trim();
    }

    /**
     * Reads a property from db.properties with a fallback default.
     */
    public static String getProperty(String propertyKey, String defaultValue) {
        String value = PROPERTIES.getProperty(propertyKey);
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        return value.trim();
    }
}
