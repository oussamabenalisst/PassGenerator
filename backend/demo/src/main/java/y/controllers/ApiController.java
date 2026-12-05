package y.controllers;

import io.javalin.Javalin;

public class ApiController {
    public static void registerRoutes(Javalin app) {
        app.get("/api/hello", HelloController::hello);
        app.get("/api/db/test", DatabaseController::testConnection);
        app.post("/api/users/admin", UsersApi::addAdminUser);
    }
}
