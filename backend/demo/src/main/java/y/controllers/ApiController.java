package y.controllers;

import io.javalin.Javalin;

public class ApiController {
    public static void registerRoutes(Javalin app) {
        app.get("/api/db/test", DatabaseController::testConnection);
        app.post("/api/auth/register", auth::RegisterUser);
        app.post("/api/auth/login", auth::LoginUser);
    }
}
