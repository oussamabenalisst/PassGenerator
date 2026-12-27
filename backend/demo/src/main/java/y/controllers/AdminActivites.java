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

    private static String fmtDate(java.util.Date d) {
        if (d == null) return "";
        java.time.LocalDateTime ldt = new java.sql.Timestamp(d.getTime()).toLocalDateTime();
        return ldt.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
    }

    private static Claims requireAdmin(Context ctx) {
        String authorization = ctx.header("Authorization");
        if (authorization == null || !authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
            ctx.status(401).json(Map.of("status", "error", "message", "Unauthorized"));
            return null;
        }

        String token = authorization.substring(7).trim();
        if (token.isEmpty()) {
            ctx.status(401).json(Map.of("status", "error", "message", "Unauthorized"));
            return null;
        }

        Claims claims;
        try {
            claims = JwtService.getClaims(token);
        } catch (JwtException e) {
            ctx.status(401).json(Map.of("status", "error", "message", "Unauthorized"));
            return null;
        }

        if (!"access".equals(claims.get("token_type"))) {
            ctx.status(401).json(Map.of("status", "error", "message", "Unauthorized"));
            return null;
        }

        Object idClaim = claims.get("id_user");
        if (!(idClaim instanceof Number userIdNumber)) {
            ctx.status(401).json(Map.of("status", "error", "message", "Unauthorized"));
            return null;
        }
        long userId = userIdNumber.longValue();
        if (userId < 1 || userId > Integer.MAX_VALUE || userIdNumber.doubleValue() != userId) {
            ctx.status(401).json(Map.of("status", "error", "message", "Unauthorized"));
            return null;
        }

        Object roleClaim = claims.get("id_role");
        int roleId;
        if (roleClaim instanceof Number roleNumber) {
            roleId = roleNumber.intValue();
        } else {
            ctx.status(401).json(Map.of("status", "error", "message", "Unauthorized"));
            return null;
        }
        if (roleId != 1) {
            ctx.status(403).json(Map.of("status", "error", "message", "Forbidden"));
            return null;
        }

        Users admin = new Users((int) userId, null, null, null, null, 0).getUserById((int) userId);
        if (admin == null) {
            ctx.status(401).json(Map.of("status", "error", "message", "Unauthorized"));
            return null;
        }
        return claims;
    }

    public static void GetUsers(Context ctx) {
        if (requireAdmin(ctx) == null) {
            return;
        }
        Users probe = new Users(0, null, null, null, null, 0);
        List<Users> users = probe.getAllUsers();
        List<Map<String, Object>> usersList = new ArrayList<>();
        for (Users u : users) {
            Map<String, Object> userMap = new LinkedHashMap<>();
            userMap.put("id_user", u.getId_user());
            userMap.put("email", asString(u.getEmail()));
            userMap.put("username", asString(u.getUsername()));
            userMap.put("phone", asString(u.getPhone()));
            userMap.put("date_created", fmtDate(u.getDate_created()));
            userMap.put("id_role", u.getId_role());
            usersList.add(userMap);
        }
        ctx.status(200).json(Map.of("status", "success", "users", usersList));
    }

    public static void updateUser(Context ctx) {
        if (requireAdmin(ctx) == null) {
            return;
        }
        try {
            int id = Integer.parseInt(ctx.pathParam("id"));
            if (id < 1) {
                ctx.status(400).json(Map.of("status", "error", "message", "Invalid user id"));
                return;
            }

            Users existing = new Users(id, null, null, null, null, 0).getUserById(id);
            if (existing == null) {
                ctx.status(404).json(Map.of("status", "error", "message", "User not found"));
                return;
            }

            Map<String, Object> body = MAPPER.readValue(ctx.body(), Map.class);
            String email = asString(body.get("email"));
            String username = asString(body.get("username"));
            String phone = asString(body.get("phone"));
            String password = asString(body.get("password"));
            Object roleObj = body.get("id_role");
            int idRole = existing.getId_role();
            if (roleObj instanceof Number n) {
                idRole = n.intValue();
            } else if (roleObj != null && !asString(roleObj).isBlank()) {
                idRole = Integer.parseInt(asString(roleObj));
            }

            if (email.isBlank() || username.isBlank() || phone.isBlank()) {
                ctx.status(400).json(Map.of("status", "error", "message", "Missing required fields"));
                return;
            }

            String passwordToStore = password.isBlank() ? existing.getPassword()
                    : org.mindrot.jbcrypt.BCrypt.hashpw(password, org.mindrot.jbcrypt.BCrypt.gensalt());
            Users user = new Users(id, email, username, phone, passwordToStore, idRole);
            if (!password.isBlank()) {
                Users validator = new Users(id, email, username, phone, password, idRole);
                if (!validator.isValid()) {
                    ctx.status(400).json(Map.of("status", "error", "message", "Invalid user data"));
                    return;
                }
            } else {
                Users validator = new Users(id, email, username, phone, "TempPass@1", idRole);
                if (!validator.isValidEmail() || !validator.isValidUsername() || !validator.isValidPhone()) {
                    ctx.status(400).json(Map.of("status", "error", "message", "Invalid user data"));
                    return;
                }
            }

            boolean updated = user.update();
            if (updated) {
                ctx.status(200).json(Map.of("status", "success", "message", "User updated successfully"));
            } else {
                ctx.status(500).json(Map.of("status", "error", "message", "Failed to update user"));
            }
        } catch (NumberFormatException e) {
            ctx.status(400).json(Map.of("status", "error", "message", "Invalid user id"));
        } catch (Exception e) {
            ctx.status(500).json(Map.of("status", "error", "message", e.getMessage()));
        }
    }

    public static void deleteUser(Context ctx) {
        if (requireAdmin(ctx) == null) {
            return;
        }
        try {
            int id = Integer.parseInt(ctx.pathParam("id"));
            if (id < 1) {
                ctx.status(400).json(Map.of("status", "error", "message", "Invalid user id"));
                return;
            }
            Users existing = new Users(id, null, null, null, null, 0).getUserById(id);
            if (existing == null) {
                ctx.status(404).json(Map.of("status", "error", "message", "User not found"));
                return;
            }
            boolean deleted = existing.delete();
            if (deleted) {
                ctx.status(200).json(Map.of("status", "success", "message", "User deleted successfully"));
            } else {
                ctx.status(500).json(Map.of("status", "error", "message", "Failed to delete user"));
            }
        } catch (NumberFormatException e) {
            ctx.status(400).json(Map.of("status", "error", "message", "Invalid user id"));
        } catch (Exception e) {
            ctx.status(500).json(Map.of("status", "error", "message", e.getMessage()));
        }
    }

    public static void GetNumberAccounts(Context ctx) {
        if (requireAdmin(ctx) == null) {
            return;
        }
        Accounts account = new Accounts(0, null, null, null, null, null);
        List<Accounts> accounts = account.getAllAccounts();
        ctx.status(200).json(Map.of("status", "success", "number_of_accounts", accounts.size()));
    }

}
