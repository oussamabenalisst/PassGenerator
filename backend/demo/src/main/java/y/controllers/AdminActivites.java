package y.controllers;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.javalin.http.Context;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import y.utils.JwtService;
import y.classes.Users;
import y.classes.Accounts;
import java.util.List;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

public class AdminActivites {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static String asString(Object o) {
        return o == null ? "" : o.toString();
    }

    public static void GetUsers(Context ctx) {
        String authorization = ctx.header("Authorization");
        if (authorization == null || !authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
            ctx.status(401).json(Map.of("status", "error", "message", "Unauthorized"));
            return;
        }

        String token = authorization.substring(7).trim();
        if (token.isEmpty()) {
            ctx.status(401).json(Map.of("status", "error", "message", "Unauthorized"));
            return;
        }

        Claims claims;
        try {
            claims = JwtService.getClaims(token);
        } catch (JwtException e) {
            ctx.status(401).json(Map.of("status", "error", "message", "Unauthorized"));
            return;
        }

        if (!"access".equals(claims.get("token_type"))) {
            ctx.status(401).json(Map.of("status", "error", "message", "Unauthorized"));
            return;
        }

        Object idClaim = claims.get("id_user");
        Object roleClaim = claims.get("role");
        if (!(idClaim instanceof Number userIdNumber)) {
            ctx.status(401).json(Map.of("status", "error", "message", "Unauthorized"));
            return;
        }
        if (!(roleClaim instanceof String role) || !"admin".equals(role)) {
            ctx.status(401).json(Map.of("status", "error", "message", "Unauthorized"));
            return;
        }
        long userId = userIdNumber.longValue();
        if (userId < 1 || userId > Integer.MAX_VALUE || userIdNumber.doubleValue() != userId) {
            ctx.status(401).json(Map.of("status", "error", "message", "Unauthorized"));
            return;
        }
        Users user = new Users((int) userId, null, null, null, null, 0)
                .getUserById((int) userId);
        if (user == null) {
            ctx.status(404).json(Map.of("status", "error", "message", "User not found"));
            return;
        }
        List<Users> users = user.getAllUsers();
        List<Map<String, Object>> usersList = new ArrayList<>();
        for (Users u : users) {
            Map<String, Object> userMap = new LinkedHashMap<>();
            userMap.put("id_user", u.getId_user());
            userMap.put("email", asString(u.getEmail()));
            userMap.put("username", asString(u.getUsername()));
            userMap.put("phone", asString(u.getPhone()));
            userMap.put("date_created", asString(u.getDate_created()));
            userMap.put("role", asString(u.getId_role()));
            usersList.add(userMap);
        }
        ctx.json(Map.of("status", "success", "users", usersList));
    }

    public static void updateUser(Context ctx) {
        String authorization = ctx.header("Authorization");
        if (authorization == null || !authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
            ctx.status(401).json(Map.of("status", "error", "message", "Unauthorized"));
            return;
        }

        String token = authorization.substring(7).trim();
        if (token.isEmpty()) {
            ctx.status(401).json(Map.of("status", "error", "message", "Unauthorized"));
            return;
        }

        Claims claims;
        try {
            claims = JwtService.getClaims(token);
        } catch (JwtException e) {
            ctx.status(401).json(Map.of("status", "error", "message", "Unauthorized"));
            return;
        }

        if (!"access".equals(claims.get("token_type"))) {
            ctx.status(401).json(Map.of("status", "error", "message", "Unauthorized"));
            return;
        }

        Object roleClaim = claims.get("role");
        if (!(roleClaim instanceof String role) || !"admin".equals(role)) {
            ctx.status(401).json(Map.of("status", "error", "message", "Unauthorized"));
            return;
        }
        // get the user data from the request body
        Users user = ctx.bodyAsClass(Users.class);

        if (user.isValid()) {
            ctx.status(400).json(Map.of("status", "error", "message", "Invalid user data"));
            return;
        }
        boolean updated = user.update();
        if (updated) {
            ctx.json(Map.of("status", "success", "message", "User updated successfully"));
        } else {
            ctx.status(500).json(Map.of("status", "error", "message", "Failed to update user"));
        }
    }

    public static void deleteUser(Context ctx) {
        String authorization = ctx.header("Authorization");
        if (authorization == null || !authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
            ctx.status(401).json(Map.of("status", "error", "message", "Unauthorized"));
            return;
        }

        String token = authorization.substring(7).trim();
        if (token.isEmpty()) {
            ctx.status(401).json(Map.of("status", "error", "message", "Unauthorized"));
            return;
        }

        Claims claims;
        try {
            claims = JwtService.getClaims(token);
        } catch (JwtException e) {
            ctx.status(401).json(Map.of("status", "error", "message", "Unauthorized"));
            return;
        }

        if (!"access".equals(claims.get("token_type"))) {
            ctx.status(401).json(Map.of("status", "error", "message", "Unauthorized"));
            return;
        }

        Object roleClaim = claims.get("role");
        if (!(roleClaim instanceof String role) || !"admin".equals(role)) {
            ctx.status(401).json(Map.of("status", "error", "message", "Unauthorized"));
            return;
        }
        int id_user = ctx.formParamAsClass("id_user", Integer.class).getOrDefault(0);
        Users user = new Users(id_user, null, null, null, null, 0);
        boolean deleted = user.delete();
        if (deleted) {
            ctx.json(Map.of("status", "success", "message", "User deleted successfully"));
        } else {
            ctx.status(500).json(Map.of("status", "error", "message", "Failed to delete user"));
        }
    }

    public static void GetNumberAccounts(Context ctx) {
        String authorization = ctx.header("Authorization");
        if (authorization == null || !authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
            ctx.status(401).json(Map.of("status", "error", "message", "Unauthorized"));
            return;
        }

        String token = authorization.substring(7).trim();
        if (token.isEmpty()) {
            ctx.status(401).json(Map.of("status", "error", "message", "Unauthorized"));
            return;
        }

        Claims claims;
        try {
            claims = JwtService.getClaims(token);
        } catch (JwtException e) {
            ctx.status(401).json(Map.of("status", "error", "message", "Unauthorized"));
            return;
        }

        if (!"access".equals(claims.get("token_type"))) {
            ctx.status(401).json(Map.of("status", "error", "message", "Unauthorized"));
            return;
        }

        Object roleClaim = claims.get("role");
        if (!(roleClaim instanceof String role) || !"admin".equals(role)) {
            ctx.status(401).json(Map.of("status", "error", "message", "Unauthorized"));
            return;
        }
        Accounts account = new Accounts(null);
        List<Accounts> accounts = account.getAllAccounts();
        ctx.json(Map.of("status", "success", "number_of_accounts", accounts.size()));
    }

}
