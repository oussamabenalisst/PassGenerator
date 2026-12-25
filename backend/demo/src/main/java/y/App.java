package y;

import io.javalin.Javalin;
import y.controllers.ApiController;
import y.utils.DatabaseConnection;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public class App {

    private static final int PORT = 7000;
    private static final String FRONTEND_DIST = "../../frontend/dist";

    public static void main(String[] args) {
        File distDir = new File(FRONTEND_DIST);
        System.out.println("FRONTEND_DIST path: " + distDir.getAbsolutePath());
        System.out.println("FRONTEND_DIST exists: " + distDir.exists());

        Javalin app = Javalin.create(config -> {
            config.http.defaultContentType = "application/json; charset=utf-8";
        }).start(PORT);

        app.before(ctx -> {
            ctx.header("Cache-Control", "no-cache, no-store, must-revalidate");
            ctx.header("Pragma", "no-cache");
            ctx.header("Expires", "0");
        });

        app.get("/", ctx -> serveIndex(ctx));

        ApiController.registerRoutes(app);

        DatabaseConnection.init();
        System.out.println("Database connection: " + (DatabaseConnection.testConnection() ? "connected" : "error"));

        app.get("/*", ctx -> {
            String path = ctx.path();
            if (path.equals("/") || path.isEmpty()) {
                serveIndex(ctx);
                return;
            }
            File file = new File(FRONTEND_DIST, path);
            if (file.exists() && file.isFile()) {
                ctx.contentType(contentTypeFor(file.getName()));
                ctx.result(Files.readAllBytes(file.toPath()));
                return;
            }
            serveIndex(ctx);
        });

        System.out.println("Backend Javalin démarré sur http://localhost:" + PORT);
    }

    private static void serveIndex(io.javalin.http.Context ctx) throws Exception {
        File index = new File(FRONTEND_DIST, "index.html");
        if (index.exists()) {
            ctx.contentType("text/html; charset=utf-8");
            ctx.result(Files.readString(index.toPath(), StandardCharsets.UTF_8));
        } else {
            ctx.status(404).contentType("text/html; charset=utf-8").result("""
                    <!DOCTYPE html>
                    <html lang="fr">
                    <head><meta charset="UTF-8"><title>PassGenerator</title></head>
                    <body>
                      <h1>PassGenerator</h1>
                      <p>L'interface frontend n'est pas construite. Veuillez exécuter <code>npm run build</code> dans le dossier frontend.</p>
                    </body>
                    </html>
                    """);
        }
    }

    private static String contentTypeFor(String fileName) {
        String lower = fileName.toLowerCase();
        if (lower.endsWith(".css")) return "text/css; charset=utf-8";
        if (lower.endsWith(".js") || lower.endsWith(".mjs")) return "application/javascript; charset=utf-8";
        if (lower.endsWith(".html")) return "text/html; charset=utf-8";
        if (lower.endsWith(".json") || lower.endsWith(".map")) return "application/json; charset=utf-8";
        if (lower.endsWith(".svg")) return "image/svg+xml; charset=utf-8";
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) return "image/jpeg";
        if (lower.endsWith(".ico")) return "image/x-icon";
        if (lower.endsWith(".woff")) return "font/woff";
        if (lower.endsWith(".woff2")) return "font/woff2";
        return "application/octet-stream";
    }
}
