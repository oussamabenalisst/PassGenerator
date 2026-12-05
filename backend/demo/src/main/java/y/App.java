package y;

import io.javalin.Javalin;
import y.controllers.ApiController;
import y.utils.DatabaseConnection;

import java.io.File;
import java.nio.file.Files;

public class App {

    private static final int PORT = 7000;
    private static final String FRONTEND_DIST = "../../frontend/dist";

    public static void main(String[] args) {
        File distDir = new File(FRONTEND_DIST);
        System.out.println("FRONTEND_DIST path: " + distDir.getAbsolutePath());
        System.out.println("FRONTEND_DIST exists: " + distDir.exists());

        Javalin app = Javalin.create().start(PORT);

        app.get("/", ctx -> {
            File index = new File(FRONTEND_DIST, "index.html");
            if (index.exists()) {
                ctx.header("Cache-Control", "no-cache, no-store, must-revalidate");
                ctx.header("Pragma", "no-cache");
                ctx.header("Expires", "0");
                ctx.result(new String(Files.readAllBytes(index.toPath())));
                ctx.contentType("text/html; charset=utf-8");
            } else {
                ctx.header("Cache-Control", "no-cache, no-store, must-revalidate");
                ctx.header("Pragma", "no-cache");
                ctx.header("Expires", "0");
                ctx.html(
                        "<!DOCTYPE html><html><head><meta charset=\"UTF-8\"><title>PassGenerator</title></head><body><h1>PassGenerator</h1><p>L'interface frontend n'est pas construite. Veuillez exécuter <code>npm run build</code> dans le dossier frontend.</p></body></html>");
            }
        });
        ApiController.registerRoutes(app);

        boolean dbConnected = DatabaseConnection.testConnection();
        System.out.println("Database connection: " + (dbConnected ? "connected" : "error"));

        app.get("/*", ctx -> {
            String path = ctx.path();
            if (path.equals("/") || path.isEmpty()) {
                path = "/index.html";
            }
            File file = new File(FRONTEND_DIST, path);
            if (file.exists() && file.isFile()) {
                String fileName = file.getName();
                if (fileName.endsWith(".css")) {
                    ctx.contentType("text/css");
                } else if (fileName.endsWith(".js")) {
                    ctx.contentType("application/javascript");
                } else if (fileName.endsWith(".png")) {
                    ctx.contentType("image/png");
                } else if (fileName.endsWith(".svg")) {
                    ctx.contentType("image/svg+xml");
                } else if (fileName.endsWith(".ico")) {
                    ctx.contentType("image/x-icon");
                } else {
                    ctx.contentType("text/plain");
                }
                ctx.header("Cache-Control", "no-cache, no-store, must-revalidate");
                ctx.header("Pragma", "no-cache");
                ctx.header("Expires", "0");
                ctx.result(new String(Files.readAllBytes(file.toPath())));
            } else {
                File index = new File(FRONTEND_DIST, "index.html");
                if (index.exists()) {
                    ctx.header("Cache-Control", "no-cache, no-store, must-revalidate");
                    ctx.header("Pragma", "no-cache");
                    ctx.header("Expires", "0");
                    ctx.result(new String(Files.readAllBytes(index.toPath())));
                    ctx.contentType("text/html; charset=utf-8");
                } else {
                    ctx.status(404).result("Not Found");
                }
            }
        });

        System.out.println("Backend Javalin démarré sur http://localhost:" + PORT);
    }
}
