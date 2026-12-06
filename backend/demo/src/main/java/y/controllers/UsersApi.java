package y.controllers;

import y.classes.Users;
import io.javalin.http.Context;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;

public class UsersApi {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    public static void addUser(Context ctx) {
        try {
            Map<String, Object> body = MAPPER.readValue(ctx.body(), Map.class);

            Users user = new Users(
                    asString(body.get("email")),
                    asString(body.get("username")),
                    asString(body.get("password")));
            if (!user.isValid()) {
                ctx.status(400).json(Map.of("status", "error", "message", "Invalid user data"));
                return;
            }
            boolean success = user.save();
            if (success) {
                ctx.json(Map.of("status", "success", "message", "User added successfully"));
            } else {
                ctx.status(500).json(Map.of("status", "error", "message", "Failed to add user"));
            }
        } catch (Exception e) {
            System.err.println("Error adding user: " + e.getMessage());
            ctx.status(500).json(Map.of("status", "error", "message", e.getMessage()));
        }
    }

    private static String asString(Object o) {
        return o == null ? "" : o.toString();
    }
}
