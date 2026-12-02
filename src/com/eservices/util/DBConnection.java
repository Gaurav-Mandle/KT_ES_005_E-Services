package com.eservices.util;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Manages MySQL JDBC connections using configuration from config/db.properties.
 */
public class DBConnection {
    private static final Properties props = new Properties();

    static {
        try (InputStream in = new FileInputStream("config/db.properties")) {
            props.load(in);
        } catch (IOException e) {
            // Fallback defaults if config file is missing
            props.setProperty("db.url", "jdbc:mysql://localhost:3306/e_services_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC");
            props.setProperty("db.user", "root");
            props.setProperty("db.password", "root");
            props.setProperty("server.port", "8080");
        }
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            System.err.println("MySQL JDBC Driver not found on classpath: " + e.getMessage());
        }
    }

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(
                props.getProperty("db.url"),
                props.getProperty("db.user"),
                props.getProperty("db.password")
        );
    }

    public static int getServerPort() {
        try {
            return Integer.parseInt(props.getProperty("server.port", "8080").trim());
        } catch (NumberFormatException e) {
            return 8080;
        }
    }
}
