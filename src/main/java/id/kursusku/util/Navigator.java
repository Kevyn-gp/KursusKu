package id.kursusku.util;

import id.kursusku.controller.DashboardController;
import id.kursusku.controller.LoginController;
import id.kursusku.model.User;
import id.kursusku.service.Services;
import javafx.animation.FadeTransition;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Objects;

/** Mengatur perpindahan antar halaman, tema, dan merakit dependensi controller. */
public class Navigator {

    private final Stage stage;
    private final Services services = Services.create(new Database());
    private final StackPane host = new StackPane();

    public Navigator(Stage stage) {
        this.stage = stage;
        Scene scene = new Scene(host, 1120, 660);
        scene.getStylesheets().add(Theme.stylesheet());
        host.getStyleClass().add("host");
        Theme.apply(host);
        stage.setScene(scene);
        stage.setMinWidth(1040);
        stage.setMinHeight(580);
    }

    public void showLogin() {
        FXMLLoader loader = loader("login.fxml");
        Parent root = load(loader);
        loader.<LoginController>getController().init(services.auth(), this);
        show(root, "KursusKu - Masuk");
    }

    public void showDashboard(User user) {
        FXMLLoader loader = loader("dashboard.fxml");
        Parent root = load(loader);
        loader.<DashboardController>getController().init(user, services, this);
        show(root, "KursusKu - Dashboard");
    }

    /** Mengganti tema dengan efek memudar dari tampilan lama. */
    public void toggleTheme() {
        WritableImage before = host.snapshot(null, null);
        Theme.toggle();
        Theme.apply(host);
        ImageView overlay = new ImageView(before);
        overlay.setManaged(false);
        overlay.setMouseTransparent(true);
        overlay.setFitWidth(host.getWidth());
        overlay.setFitHeight(host.getHeight());
        host.getChildren().add(overlay);
        FadeTransition fade = new FadeTransition(Duration.millis(350), overlay);
        fade.setToValue(0);
        fade.setOnFinished(event -> host.getChildren().remove(overlay));
        fade.play();
    }

    public static FXMLLoader loader(String fxml) {
        return new FXMLLoader(Objects.requireNonNull(
                Navigator.class.getResource("/fxml/" + fxml), "FXML tidak ditemukan: " + fxml));
    }

    public static Parent load(FXMLLoader loader) {
        try {
            return loader.load();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void show(Parent root, String title) {
        stage.setTitle(title);
        host.getChildren().setAll(root);
        Animations.fadeUp(root, 0);
    }
}
