package y;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.web.WebView;
import javafx.stage.Stage;

public class DesktopLauncher extends Application {

    private static final String BACKEND_URL = "http://localhost:7000/?v=" + System.currentTimeMillis();

    @Override
    public void start(Stage primaryStage) {
        WebView webView = new WebView();
        webView.getEngine().load(BACKEND_URL);

        Scene scene = new Scene(webView, 1024, 768);
        primaryStage.setTitle("PassGenerator");
        primaryStage.setScene(scene);
        primaryStage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
