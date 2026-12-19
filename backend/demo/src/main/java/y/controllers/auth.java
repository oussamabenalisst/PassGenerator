package y.controllers;

import y.classes.Users;
import io.javalin.http.Context;
import y.utils.JwtService;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import java.util.Map;

public class Auth {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final JwtService jwtService = new JwtService();

    public static void RegisterUser(Context ctx) {
        try {
            Map<String, Object> body = MAPPER.readValue(ctx.body(), Map.class);

            Users user = new Users(
                    asString(body.get("email")),
                    asString(body.get("email").toString().substring(0, body.get("email").toString().indexOf("@"))),
                    asString(body.get("phone")),
                    asString(body.get("password")));
            if (!user.isValid()) {
                ctx.status(400).json(Map.of("status", "error", "message", "Invalid user data"));
                return;
            }
            if (user.exists()) {
                ctx.status(400).json(Map.of("status", "error", "message", "User already exists"));
                return;
            }
            boolean success = user.save();
            if (success) {
                String accessToken = jwtService.generateAccessToken(user);
                String refreshToken = jwtService.generateRefreshToken(user);
                ctx.json(Map.of(
                        "status", "success",
                        "message", "User added successfully",
                        "accessToken", accessToken,
                        "refreshToken", refreshToken));
            } else {
                ctx.status(500).json(Map.of("status", "error", "message", "Failed to add user"));
            }
        } catch (Exception e) {
            System.err.println("Error adding user: " + e.getMessage());
            ctx.status(500).json(Map.of("status", "error", "message", e.getMessage()));
        }
    }

    public static void LoginUser(Context ctx) {
        try {
            Map<String, Object> body = MAPPER.readValue(ctx.body(), Map.class);
            String email = asString(body.get("email"));
            String password = asString(body.get("password"));
            Users user = new Users(
                    email,
                    email.substring(0, email.indexOf("@")),
                    "",
                    password);
            if (!user.isValidEmail() || !user.isValidPassword()) {
                ctx.status(400).json(Map.of("status", "error", "message", "Invalid email or password format"));
                return;
            }
            user = user.getUserByEmail();
            if (user == null || !user.checkPassword(password)) {
                ctx.status(401).json(Map.of("status", "error", "message", "Invalid email or password"));
                return;
            }

            String accessToken = jwtService.generateAccessToken(user);
            String refreshToken = jwtService.generateRefreshToken(user);
            ctx.json(Map.of(
                    "status", "success",
                    "message", "Login successful",
                    "accessToken", accessToken,
                    "refreshToken", refreshToken));
        } catch (Exception e) {
            System.err.println("Error logging in user: " + e.getMessage());
            ctx.status(500).json(Map.of("status", "error", "message", e.getMessage()));
        }
    }

    public static void RefreshToken(Context ctx) {
        try {
            Map<String, Object> body = MAPPER.readValue(ctx.body(), Map.class);
            String refreshToken = asString(body.get("refreshToken"));
            if (refreshToken.isBlank()) {
                ctx.status(400).json(Map.of("status", "error", "message", "refreshToken is required"));
                return;
            }

            Claims claims;
            try {
                claims = JwtService.getClaims(refreshToken);
            } catch (JwtException | IllegalArgumentException e) {
                ctx.status(401).json(Map.of("status", "error", "message", "Invalid or expired refresh token"));
                return;
            }

            if (!"refresh".equals(claims.get("token_type"))) {
                ctx.status(401).json(Map.of("status", "error", "message", "Invalid token type"));
                return;
            }

            Object idClaim = claims.get("id_user");
            if (!(idClaim instanceof Number userIdNumber)) {
                ctx.status(401).json(Map.of("status", "error", "message", "Invalid token"));
                return;
            }
            long userId = userIdNumber.longValue();
            if (userId < 1 || userId > Integer.MAX_VALUE || userIdNumber.doubleValue() != userId) {
                ctx.status(401).json(Map.of("status", "error", "message", "Invalid token"));
                return;
            }

            Users user = new Users((int) userId, null, null, null, null, 0).getUserById((int) userId);
            if (user == null) {
                ctx.status(401).json(Map.of("status", "error", "message", "User not found"));
                return;
            }

            String newAccessToken = jwtService.generateAccessToken(user);
            String newRefreshToken = jwtService.generateRefreshToken(user);
            ctx.json(Map.of(
                    "status", "success",
                    "message", "Token refreshed successfully",
                    "accessToken", newAccessToken,
                    "refreshToken", newRefreshToken));
        } catch (Exception e) {
            System.err.println("Error refreshing token: " + e.getMessage());
            ctx.status(500).json(Map.of("status", "error", "message", e.getMessage()));
        }
    }

    private static String asString(Object o) {
        return o == null ? "" : o.toString();
    }
}
