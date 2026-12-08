package y.controllers;

import io.javalin.http.Context;
import y.utils.DatabaseConnection;
import java.util.Map;

public class DatabaseController {

    public static void testConnection(Context ctx) {
        boolean connected = DatabaseConnection.testConnection();
        if (connected) {
            ctx.json(Map.of("status", "connected", "message", "Database connection successful"));
        } else {
            ctx.status(500).json(Map.of("status", "error", "message", "Database connection failed"));
        }
    }
}
