package com.greenside.servlet;

import com.greenside.dao.UserDAO;
import com.greenside.model.User;
import com.greenside.util.JsonUtil;
import com.greenside.util.PasswordUtil;
import com.greenside.util.TokenUtil;
import com.greenside.util.ValidationUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Handles authentication endpoints:
 *   POST /api/auth/signup
 *   POST /api/auth/login
 */
public class AuthServlet extends HttpServlet {

    private transient UserDAO userDAO;

    @Override
    public void init() throws ServletException {
        this.userDAO = new UserDAO();
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String pathInfo = req.getPathInfo();

        if ("/signup".equals(pathInfo)) {
            handleSignup(req, resp);
        } else if ("/login".equals(pathInfo)) {
            handleLogin(req, resp);
        } else {
            JsonUtil.sendError(resp, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found");
        }
    }

    private void handleSignup(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try {
            SignupRequest body = JsonUtil.readJson(req, SignupRequest.class);

            String name = ValidationUtil.trimToNull(body.name);
            String email = ValidationUtil.normalizeEmail(body.email);
            String password = body.password;

            if (name == null || email == null || ValidationUtil.isBlank(password)) {
                JsonUtil.sendError(resp, HttpServletResponse.SC_BAD_REQUEST, "Name, email, and password are required");
                return;
            }
            if (ValidationUtil.exceedsLength(name, 100)) {
                JsonUtil.sendError(resp, HttpServletResponse.SC_BAD_REQUEST, "Name must be 100 characters or fewer");
                return;
            }
            if (!ValidationUtil.isValidEmail(email) || ValidationUtil.exceedsLength(email, 150)) {
                JsonUtil.sendError(resp, HttpServletResponse.SC_BAD_REQUEST, "Please enter a valid email address");
                return;
            }
            if (!ValidationUtil.isValidPassword(password)) {
                JsonUtil.sendError(resp, HttpServletResponse.SC_BAD_REQUEST,
                        "Password must be between 6 and 128 characters");
                return;
            }

            if (userDAO.existsByEmail(email)) {
                JsonUtil.sendError(resp, HttpServletResponse.SC_CONFLICT, "Email is already registered");
                return;
            }

            String hashedPassword = PasswordUtil.hashPassword(password);
            User newUser = new User(name, email, hashedPassword);
            userDAO.createUser(newUser);

            JsonUtil.sendMessage(resp, HttpServletResponse.SC_CREATED, "User registered successfully");

        } catch (IllegalArgumentException e) {
            JsonUtil.sendError(resp, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (SQLException e) {
            if ("23000".equals(e.getSQLState())) {
                JsonUtil.sendError(resp, HttpServletResponse.SC_CONFLICT, "Email is already registered");
                return;
            }
            getServletContext().log("Database error during signup", e);
            JsonUtil.sendError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to register user right now");
        }
    }

    private void handleLogin(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try {
            LoginRequest body = JsonUtil.readJson(req, LoginRequest.class);

            String email = ValidationUtil.normalizeEmail(body.email);
            String password = body.password;

            if (email == null || ValidationUtil.isBlank(password)) {
                JsonUtil.sendError(resp, HttpServletResponse.SC_BAD_REQUEST, "Email and password are required");
                return;
            }

            Optional<User> optionalUser = userDAO.findByEmail(email);
            if (optionalUser.isEmpty()) {
                JsonUtil.sendError(resp, HttpServletResponse.SC_UNAUTHORIZED, "Invalid email or password");
                return;
            }

            User user = optionalUser.get();
            if (!PasswordUtil.verifyPassword(password, user.getPasswordHash())) {
                JsonUtil.sendError(resp, HttpServletResponse.SC_UNAUTHORIZED, "Invalid email or password");
                return;
            }

            String token = TokenUtil.generateToken(user.getId(), user.getEmail());

            Map<String, Object> userSummary = new LinkedHashMap<>();
            userSummary.put("id", user.getId());
            userSummary.put("name", user.getName());
            userSummary.put("email", user.getEmail());

            Map<String, Object> responseBody = new LinkedHashMap<>();
            responseBody.put("message", "Login successful");
            responseBody.put("token", token);
            responseBody.put("user", userSummary);

            JsonUtil.sendJson(resp, HttpServletResponse.SC_OK, responseBody);

        } catch (IllegalArgumentException e) {
            JsonUtil.sendError(resp, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (IllegalStateException e) {
            getServletContext().log("Token configuration error during login", e);
            JsonUtil.sendError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Server authentication misconfigured");
        } catch (SQLException e) {
            getServletContext().log("Database error during login", e);
            JsonUtil.sendError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to process login right now");
        }
    }

    private static class SignupRequest {
        String name;
        String email;
        String password;
    }

    private static class LoginRequest {
        String email;
        String password;
    }
}
