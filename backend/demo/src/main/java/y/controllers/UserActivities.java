package y.controllers;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.javalin.http.Context;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import y.utils.JwtService;
import y.classes.Users;
import y.classes.Accounts;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

public class UserActivities {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static String asString(Object o) {
        return o == null ? "" : o.toString();
    }

    public static void CreateAdminUser(Context ctx) {
        Users user = new Users("benalio248@gmail.com", "admin", "+21622626245", "MyPass@2024", 1);
        boolean isCreated = user.save();
        if (!isCreated) {
            ctx.status(500).json(Map.of("status", "error", "message", "Failed to create admin user"));
            return;
        }
        ctx.status(201).json(Map.of(
                "status", "success",
                "message", "Admin user created successfully",
                "data", Map.of(
                        "id_user", user.getId_user(),
                        "email", user.getEmail(),
                        "username", user.getUsername(),
                        "phone", user.getPhone(),
                        "date_created", user.getDate_created(),
                        "id_role", user.getId_role())));
    }

    public static void profile(Context ctx) {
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
        if (!(idClaim instanceof Number userIdNumber)) {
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
        Accounts account = new Accounts(user);
        List<Accounts> accounts = account.getAllAccountsUser();
        int totalAccounts = accounts.size();
        ctx.status(200).json(Map.of(
                "status", "success",
                "message", "User profile retrieved successfully",
                "data", Map.of(
                        "user", Map.of(
                                "id_user", user.getId_user(),
                                "email", user.getEmail(),
                                "username", user.getUsername(),
                                "phone", user.getPhone(),
                                "date_created", user.getDate_created(),
                                "id_role", user.getId_role()),
                        "accounts", accounts.stream().map(acc -> {
                            Map<String, Object> accMap = new LinkedHashMap<>();
                            accMap.put("id_account", acc.getId_account());
                            accMap.put("account_type", acc.getAccount_type());
                            accMap.put("account_username", acc.getAccount_username());
                            accMap.put("account_pass", acc.getAccount_pass());
                            accMap.put("date_created", acc.getDate_created());
                            accMap.put("date_updated", acc.getDate_updated());
                            return accMap;
                        }).toList(),
                        "total_accounts", totalAccounts)));

    }

    public static void getUserAccounts(Context ctx) {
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
        if (!(idClaim instanceof Number userIdNumber)) {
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
        Accounts account = new Accounts(user);
        List<Accounts> accounts = account.getAllAccountsUser();
        int totalAccounts = accounts.size();
        ctx.status(200).json(Map.of(
                "status", "success",
                "message", "User accounts retrieved successfully",
                "data", Map.of(
                        "accounts", accounts.stream().map(acc -> {
                            Map<String, Object> accMap = new LinkedHashMap<>();
                            accMap.put("id_account", acc.getId_account());
                            accMap.put("account_type", acc.getAccount_type());
                            accMap.put("account_username", acc.getAccount_username());
                            return accMap;
                        }).toList(),
                        "total_accounts", totalAccounts)));
    }

    public static void getUserAccount(Context ctx) {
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
        if (!(idClaim instanceof Number userIdNumber)) {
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
        int accountId = Integer.parseInt(ctx.pathParam("id"));
        if (accountId < 1 || accountId > Integer.MAX_VALUE) {
            ctx.status(400).json(Map.of("status", "error", "message", "Invalid account ID"));
            return;
        }
        Accounts account = new Accounts(user, accountId, null, null, null, null, null);
        account = account.getAccountById();
        if (account == null) {
            ctx.status(404).json(Map.of("status", "error", "message", "Account not found"));
            return;
        }
        ctx.status(200).json(Map.of(
                "status", "success",
                "message", "User account retrieved successfully",
                "data", Map.of(
                        "id_account", account.getId_account(),
                        "account_type", account.getAccount_type(),
                        "account_username", account.getAccount_username(),
                        "account_pass", account.getAccount_pass(),
                        "date_created", account.getDate_created(),
                        "date_updated", account.getDate_updated())));

    }

    public static void updateAccount(Context ctx) {
        try {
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
            if (!(idClaim instanceof Number userIdNumber)) {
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
            int accountId = Integer.parseInt(ctx.pathParam("id"));
            if (accountId < 1 || accountId > Integer.MAX_VALUE) {
                ctx.status(400).json(Map.of("status", "error", "message", "Invalid account ID"));
                return;
            }
            Accounts account = new Accounts(user, accountId, null, null, null, null, null);
            account = account.getAccountById();
            if (account == null) {
                ctx.status(404).json(Map.of("status", "error", "message", "Account not found"));
                return;
            }
            Map<String, Object> body = MAPPER.readValue(ctx.body(), Map.class);
            String account_type = asString(body.get("account_type"));
            String account_username = asString(body.get("account_username"));
            String account_pass = asString(body.get("account_pass"));
            if (account_type.isBlank() || account_username.isBlank() || account_pass.isBlank()) {
                ctx.status(400).json(Map.of("status", "error", "message", "Missing required fields"));
                return;
            }
            account.setAccount_type(account_type);
            account.setAccount_username(account_username);
            account.setAccount_pass(account_pass);
            boolean isUpdated = account.update();
            if (!isUpdated) {
                ctx.status(500).json(Map.of("status", "error", "message", "Failed to update account"));
                return;
            }
            ctx.status(200).json(Map.of(
                    "status", "success",
                    "message", "Account updated successfully",
                    "data", Map.of(
                            "id_account", account.getId_account(),
                            "account_type", account.getAccount_type(),
                            "account_username", account.getAccount_username(),
                            "account_pass", account.getAccount_pass(),
                            "date_created", String.valueOf(account.getDate_created()),
                            "date_updated", String.valueOf(account.getDate_updated()))));
        } catch (Exception e) {
            System.err.println("Error updating account: " + e.getMessage());
            ctx.status(500).json(Map.of("status", "error", "message", e.getMessage()));
        }
    }

    public static void DeleteAccount(Context ctx) {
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
        if (!(idClaim instanceof Number userIdNumber)) {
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
        // Get the account ID from the request
        int accountId = Integer.parseInt(ctx.pathParam("id"));

        // Delete the account
        Accounts account = new Accounts(user, accountId, null, null, null, null, null);
        boolean isDeleted = account.deleteAccount();

        if (!isDeleted) {
            ctx.status(404).json(Map.of("status", "error", "message", "Account not found"));
            return;
        }

        ctx.status(200).json(Map.of("status", "success", "message", "Account deleted successfully"));
    }

    public static void addAccount(Context ctx) {
        try {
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
            if (!(idClaim instanceof Number userIdNumber)) {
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
            Map<String, Object> body = MAPPER.readValue(ctx.body(), Map.class);
            String account_type = asString(body.get("account_type"));
            String account_username = asString(body.get("account_username"));
            String account_pass = asString(body.get("account_pass"));
            if (account_type.isBlank() || account_username.isBlank() || account_pass.isBlank()) {
                ctx.status(400).json(Map.of("status", "error", "message", "Missing required fields"));
                return;
            }
            Accounts account = new Accounts(user, 0, account_type, account_username, account_pass, null, null);
            boolean isAdded = account.save();
            if (!isAdded) {
                ctx.status(500).json(Map.of("status", "error", "message", "Failed to add account"));
                return;
            }
            ctx.status(201).json(Map.of(
                    "status", "success",
                    "message", "Account added successfully",
                    "data", Map.of(
                            "id_account", account.getId_account(),
                            "account_type", account.getAccount_type(),
                            "account_username", account.getAccount_username(),
                            "account_pass", account.getAccount_pass(),
                            "date_created", String.valueOf(account.getDate_created()),
                            "date_updated", String.valueOf(account.getDate_updated()))));
        } catch (Exception e) {
            System.err.println("Error adding account: " + e.getMessage());
            ctx.status(500).json(Map.of("status", "error", "message", e.getMessage()));
        }
    }
}
