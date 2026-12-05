package y.controllers;

import y.classes.Users;
import io.javalin.http.Context;
import java.util.Map;

public class UsersApi {
    public static void addAdminUser(Context ctx) {
        Users test = new Users("admin@example.com", "admin", "password");
        boolean success = test.save();
        if (success) {
            ctx.json(Map.of("status", "success", "message", "Admin user added successfully"));
        } else {
            ctx.status(500).json(Map.of("status", "error", "message", "Failed to add admin user"));
        }

    }
}
