package y.controllers;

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
    public static void profile(Context ctx) {
        String authorization = ctx.header("Authorization");
        if (authorization == null) {
            ctx.status(401).json(Map.of("status", "error", "message", "Unauthorized"));
            return;
        }

        String token = authorization.regionMatches(true, 0, "Bearer ", 0, 7)
                ? authorization.substring(7).trim()
                : authorization.trim();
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

        if (!JwtService.validateToken(token)) {
            ctx.status(401).json(Map.of("status", "error", "message", "Unauthorized"));
            return;
        }
        Users user = new Users(
                (Integer) claims.get("id_user"),
                null,
                (String) claims.get("username"),
                null,
                null,
                (Integer) claims.get("id_role"));
        user = user.getUserById(user.getId_user());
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

}
