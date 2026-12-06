package y;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.web.WebView;
import javafx.stage.Stage;

public class DesktopLauncher extends Application {

    private static final String BACKEND_URL = "http://localhost:7000/?v=" + System.currentTimeMillis();

    @Override
    public void init() {
        System.setProperty("prism.order", "dgl");
        System.setProperty("prism.forceGPU", "true");
        System.setProperty("prism.text", "msdf");
        System.setProperty("glass.platform", "Win32");
    }

    @Override
    public void start(Stage primaryStage) {
        WebView webView = new WebView();
        webView.setContextMenuEnabled(false);
        webView.getEngine().setUserAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36");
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
