package y.controllers;

import io.javalin.Javalin;

public class ApiController {
    public static void registerRoutes(Javalin app) {
        app.get("/api/db/test", DatabaseController::testConnection);
        app.get("/api/admin", UserActivities::CreateAdminUser);
        // Auth routes
        app.post("/api/auth/register", Auth::RegisterUser);
        app.post("/api/auth/login", Auth::LoginUser);
        app.post("/api/auth/refresh", Auth::RefreshToken);
        // User routes
        app.get("/api/user/profile", UserActivities::profile);
        app.get("/api/user/accounts", UserActivities::getUserAccounts);
        app.get("/api/user/accounts/{id}", UserActivities::getUserAccount);
        app.delete("/api/user/accounts/{id}", UserActivities::DeleteAccount);
        app.put("/api/user/accounts/{id}", UserActivities::updateAccount);
        app.post("/api/user/accounts", UserActivities::addAccount);
        // Admin routes
        app.get("/api/admin/users", AdminActivites::GetUsers);
        app.get("/api/admin/accounts/number", AdminActivites::GetNumberAccounts);
        app.delete("/api/admin/users/{id}", AdminActivites::deleteUser);
        app.put("/api/admin/users/{id}", AdminActivites::updateUser);
    }
}
