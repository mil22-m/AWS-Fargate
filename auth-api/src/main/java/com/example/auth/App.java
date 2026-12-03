package com.example.auth;

import io.javalin.Javalin;
import java.io.File;
import java.sql.*;
import java.time.Instant;
import java.util.Map;

public class App {
    public static void main(String[] args) {
        String dbPath = System.getenv().getOrDefault("DB_PATH", "/data/auth.db");
        File dbFile = new File(dbPath);
        if (dbFile.getParentFile() != null) {
            dbFile.getParentFile().mkdirs();
        }
        String jdbcUrl = "jdbc:sqlite:" + dbPath;

        initDatabase(jdbcUrl);

        Javalin app = Javalin.create(config -> config.http.defaultContentType = "application/json")
                .start(8001);

        app.get("/health", ctx -> ctx.json(Map.of(
                "status", "UP",
                "service", "auth-api",
                "port", 8001
        )));

        app.post("/auth/register", ctx -> {
            LoginRequest req = ctx.bodyAsClass(LoginRequest.class);
            if (req.email == null || req.password == null || req.email.isBlank() || req.password.isBlank()) {
                ctx.status(400).json(Map.of("error", "email and password are required"));
                return;
            }
            try (Connection conn = DriverManager.getConnection(jdbcUrl);
                 PreparedStatement ps = conn.prepareStatement(
                         "INSERT INTO credentials (email, password) VALUES (?, ?)")) {
                ps.setString(1, req.email);
                ps.setString(2, req.password);
                ps.executeUpdate();
                ctx.status(201).json(Map.of("registered", true, "email", req.email));
            } catch (SQLException e) {
                ctx.status(400).json(Map.of("registered", false, "error", "User already exists in auth.db"));
            }
        });

        app.post("/auth/login", ctx -> {
            LoginRequest req = ctx.bodyAsClass(LoginRequest.class);
            boolean valid = false;

            if (req.email != null && req.password != null) {
                try (Connection conn = DriverManager.getConnection(jdbcUrl);
                     PreparedStatement ps = conn.prepareStatement(
                             "SELECT 1 FROM credentials WHERE email = ? AND password = ?")) {
                    ps.setString(1, req.email);
                    ps.setString(2, req.password);
                    try (ResultSet rs = ps.executeQuery()) {
                        valid = rs.next();
                    }
                }
            }

            try (Connection conn = DriverManager.getConnection(jdbcUrl);
                 PreparedStatement logPs = conn.prepareStatement(
                         "INSERT INTO auth_logs (email, valid, created_at) VALUES (?, ?, ?)")) {
                logPs.setString(1, req.email != null ? req.email : "");
                logPs.setInt(2, valid ? 1 : 0);
                logPs.setString(3, Instant.now().toString());
                logPs.executeUpdate();
            }

            if (valid) {
                ctx.status(200).json(Map.of(
                        "valid", true,
                        "message", "Valid credentials",
                        "email", req.email
                ));
            } else {
                ctx.status(401).json(Map.of(
                        "valid", false,
                        "message", "Invalid credentials"
                ));
            }
        });
    }

    private static void initDatabase(String jdbcUrl) {
        try (Connection conn = DriverManager.getConnection(jdbcUrl);
             Statement st = conn.createStatement()) {
            st.execute("""
                CREATE TABLE IF NOT EXISTS credentials (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    email TEXT NOT NULL UNIQUE,
                    password TEXT NOT NULL
                )
            """);
            st.execute("""
                CREATE TABLE IF NOT EXISTS auth_logs (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    email TEXT NOT NULL,
                    valid INTEGER NOT NULL,
                    created_at TEXT NOT NULL
                )
            """);
        } catch (SQLException e) {
            throw new RuntimeException("Error initializing auth database", e);
        }
    }

    public static class LoginRequest {
        public String email;
        public String password;
    }
}