package y;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.web.WebView;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

public class DesktopLauncher extends Application {

    private static final String BACKEND_URL = "http://localhost:7000/?v=" + System.currentTimeMillis();
    private double xOffset = 0;
    private double yOffset = 0;

    @Override
    public void start(Stage primaryStage) {

        primaryStage.initStyle(StageStyle.UNDECORATED);

        WebView webView = new WebView();
        webView.setContextMenuEnabled(false);
        webView.getEngine().setJavaScriptEnabled(true);
        webView.getEngine().setUserAgent(
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
        );
        webView.getEngine().load(BACKEND_URL);

        HBox titleBar = new HBox();
        titleBar.setPrefHeight(35);
        titleBar.setStyle("-fx-background-color: #000000;");
        titleBar.setAlignment(javafx.geometry.Pos.CENTER_LEFT);

        Label titleLabel = new Label("PassGenerator");
        titleLabel.setStyle("-fx-text-fill: white; -fx-font-size: 14px; -fx-font-weight: bold; -fx-padding: 0 0 0 10;");

        Region spacer = new Region();
        HBox.setHgrow(spacer, javafx.scene.layout.Priority.ALWAYS);

        Button minimizeBtn = new Button("─");
        minimizeBtn.setStyle("-fx-background-color: #000000; -fx-text-fill: #888888; -fx-cursor: hand; -fx-pref-width: 35; -fx-pref-height: 35; -fx-font-size: 16px; -fx-font-weight: bold;");
        minimizeBtn.setOnMouseEntered(e -> minimizeBtn.setStyle("-fx-background-color: #333333; -fx-text-fill: white; -fx-cursor: hand; -fx-pref-width: 35; -fx-pref-height: 35; -fx-font-size: 16px; -fx-font-weight: bold;"));
        minimizeBtn.setOnMouseExited(e -> minimizeBtn.setStyle("-fx-background-color: #000000; -fx-text-fill: #888888; -fx-cursor: hand; -fx-pref-width: 35; -fx-pref-height: 35; -fx-font-size: 16px; -fx-font-weight: bold;"));
        minimizeBtn.setOnAction(e -> primaryStage.setIconified(true));

        Button maximizeBtn = new Button("□");
        maximizeBtn.setStyle("-fx-background-color: #000000; -fx-text-fill: #888888; -fx-cursor: hand; -fx-pref-width: 35; -fx-pref-height: 35; -fx-font-size: 14px;");
        maximizeBtn.setOnMouseEntered(e -> maximizeBtn.setStyle("-fx-background-color: #333333; -fx-text-fill: white; -fx-cursor: hand; -fx-pref-width: 35; -fx-pref-height: 35; -fx-font-size: 14px;"));
        maximizeBtn.setOnMouseExited(e -> maximizeBtn.setStyle("-fx-background-color: #000000; -fx-text-fill: #888888; -fx-cursor: hand; -fx-pref-width: 35; -fx-pref-height: 35; -fx-font-size: 14px;"));
        maximizeBtn.setOnAction(e -> {
            if (primaryStage.isMaximized()) {
                primaryStage.setMaximized(false);
                maximizeBtn.setText("□");
            } else {
                primaryStage.setMaximized(true);
                maximizeBtn.setText("❐");
            }
        });

        Button closeBtn = new Button("X");
        closeBtn.setStyle("-fx-background-color: #000000; -fx-text-fill: #888888; -fx-cursor: hand; -fx-pref-width: 35; -fx-pref-height: 35; -fx-font-size: 16px; -fx-font-weight: bold;");
        closeBtn.setOnMouseEntered(e -> closeBtn.setStyle("-fx-background-color: #8b0000; -fx-text-fill: white; -fx-cursor: hand; -fx-pref-width: 35; -fx-pref-height: 35; -fx-font-size: 16px; -fx-font-weight: bold;"));
        closeBtn.setOnMouseExited(e -> closeBtn.setStyle("-fx-background-color: #000000; -fx-text-fill: #888888; -fx-cursor: hand; -fx-pref-width: 35; -fx-pref-height: 35; -fx-font-size: 16px; -fx-font-weight: bold;"));
        closeBtn.setOnAction(e -> primaryStage.close());

        titleBar.getChildren().addAll(titleLabel, spacer, minimizeBtn, maximizeBtn, closeBtn);

        titleBar.setOnMousePressed(event -> {
            xOffset = event.getSceneX();
            yOffset = event.getSceneY();
        });
        titleBar.setOnMouseDragged(event -> {
            primaryStage.setX(event.getScreenX() - xOffset);
            primaryStage.setY(event.getScreenY() - yOffset);
        });

        StackPane root = new StackPane();
        root.getChildren().add(webView);
        // لا نستخدم هامش ثابت هنا، سنستخدم VBox مع مسافة للأسفل
        StackPane.setMargin(webView, new javafx.geometry.Insets(35, 0, 0, 0));
        root.setPrefSize(1024, 768 - 35);

        VBox layout = new VBox(titleBar, root);
        layout.setStyle("-fx-background-color: #000000;");
        // جعل VBox يتوسع لملء النافذة عند التكبير
        VBox.setVgrow(root, javafx.scene.layout.Priority.ALWAYS);
        HBox.setHgrow(root, javafx.scene.layout.Priority.ALWAYS);

        Scene scene = new Scene(layout, 1024, 768);
        scene.setFill(Color.TRANSPARENT);
        primaryStage.setScene(scene);
        primaryStage.show();

        // الاستماع لتغيير حالة التكبير لضبط حجم WebView
        primaryStage.maximizedProperty().addListener((obs, wasMaximized, isNowMaximized) -> {
            if (isNowMaximized) {
                // عند التكبير، إزالة الهامش العلوي واستخدام كامل المساحة
                StackPane.setMargin(webView, new javafx.geometry.Insets(0));
            } else {
                // عند العودة للحجم الطبيعي، إعادة الهامش لشريط العنوان
                StackPane.setMargin(webView, new javafx.geometry.Insets(35, 0, 0, 0));
            }
        });
    }

    public static void main(String[] args) {
        launch(args);
    }
}
