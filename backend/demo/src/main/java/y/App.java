package y;

import java.util.Map;

import io.javalin.Javalin;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.web.WebView;
import javafx.stage.Stage;

public class App extends Application {

    private static final int PORT = 7000;

    @Override
    public void start(Stage primaryStage) {
        Javalin app = Javalin.create().start(PORT);

        app.get("/", ctx -> {
            ctx.html("<!DOCTYPE html><html><head><meta charset=\"UTF-8\"><title>PassGenerator</title></head><body><h1>PassGenerator</h1><p>Interface de bureau vide - en chargement...</p></body></html>");
        });

        app.get("/api/hello", ctx -> ctx.json(Map.of("message", "Bonjour depuis le backend Java")));

        WebView webView = new WebView();
        webView.getEngine().load("http://localhost:" + PORT + "/");

        Scene scene = new Scene(webView, 1024, 768);
        primaryStage.setTitle("PassGenerator - Application de bureau");
        primaryStage.setScene(scene);
        primaryStage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
