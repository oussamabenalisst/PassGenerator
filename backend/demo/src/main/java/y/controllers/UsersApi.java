package y.controllers;

import y.classes.Users;
import io.javalin.http.Context;
import java.util.Map;

public class UsersApi {
    public static void addUser(Context ctx) {
        Users user = ctx.bodyAsClass(Users.class);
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

    }
}
