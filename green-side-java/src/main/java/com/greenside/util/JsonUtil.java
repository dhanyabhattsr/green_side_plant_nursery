package com.greenside.util;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Shared JSON request/response utility for Jakarta Servlets using Gson.
 */
public final class JsonUtil {

    private static final Gson GSON = new GsonBuilder()
            .setDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSX")
            .create();

    private JsonUtil() {
        // Utility class
    }

    public static Gson getGson() {
        return GSON;
    }

    /**
     * Reads and parses the UTF-8 JSON request body into the target class.
     *
     * @throws IllegalArgumentException if the body is empty or malformed JSON
     */
    public static <T> T readJson(HttpServletRequest req, Class<T> clazz) throws IOException {
        req.setCharacterEncoding("UTF-8");
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = req.getReader()) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
        }

        String rawJson = sb.toString().trim();
        if (rawJson.isEmpty()) {
            throw new IllegalArgumentException("Request body must not be empty.");
        }

        try {
            T parsed = GSON.fromJson(rawJson, clazz);
            if (parsed == null) {
                throw new IllegalArgumentException("Invalid JSON request body.");
            }
            return parsed;
        } catch (JsonSyntaxException e) {
            throw new IllegalArgumentException("Invalid JSON syntax: " + e.getMessage(), e);
        }
    }

    /**
     * Writes a JSON response with the given HTTP status code.
     */
    public static void sendJson(HttpServletResponse resp, int statusCode, Object body) throws IOException {
        resp.setStatus(statusCode);
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");
        try (PrintWriter out = resp.getWriter()) {
            out.print(GSON.toJson(body));
            out.flush();
        }
    }

    /**
     * Sends a standard {"message": "..."} JSON response.
     */
    public static void sendMessage(HttpServletResponse resp, int statusCode, String message) throws IOException {
        Map<String, String> payload = new LinkedHashMap<>();
        payload.put("message", message);
        sendJson(resp, statusCode, payload);
    }

    /**
     * Sends a standard JSON error payload matching the original frontend contract.
     */
    public static void sendError(HttpServletResponse resp, int statusCode, String message) throws IOException {
        sendMessage(resp, statusCode, message);
    }

    /**
     * Extracts the raw token from an "Authorization: Bearer &lt;token&gt;" header.
     */
    public static String extractBearerToken(HttpServletRequest req) {
        String authHeader = req.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return null;
        }
        String token = authHeader.substring(7).trim();
        return token.isEmpty() ? null : token;
    }
}
