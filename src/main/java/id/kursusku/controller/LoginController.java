package id.kursusku.controller;

import id.kursusku.service.AuthService;
import id.kursusku.util.Animations;
import id.kursusku.util.Async;
import id.kursusku.util.DbErrors;
import id.kursusku.util.Navigator;
import id.kursusku.util.Theme;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

public class LoginController {

    @FXML private VBox card;
    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private Button loginButton;
    @FXML private Button themeButton;
    @FXML private Label messageLabel;

    private AuthService authService;
    private Navigator navigator;

    public void init(AuthService authService, Navigator navigator) {
        this.authService = authService;
        this.navigator = navigator;
        updateThemeButton();
        Animations.hoverLift(loginButton, 1.02);
        Animations.stagger(card.getChildren());
    }

    @FXML
    private void handleTheme() {
        navigator.toggleTheme();
        updateThemeButton();
    }

    @FXML
    private void handleLogin() {
        String username = usernameField.getText().trim();
        String password = passwordField.getText();
        if (username.isEmpty() || password.isEmpty()) {
            reject("Username dan password wajib diisi.");
            return;
        }
        loginButton.setDisable(true);
        loginButton.setText("Memeriksa...");
        messageLabel.setText("");
        Async.run(() -> authService.login(username, password), user -> {
            resetButton();
            user.ifPresentOrElse(navigator::showDashboard, () -> {
                reject("Username atau password salah.");
                passwordField.clear();
                passwordField.requestFocus();
            });
        }, error -> {
            resetButton();
            reject(DbErrors.message(error));
        });
    }

    private void reject(String message) {
        messageLabel.setText(message);
        Animations.shake(card);
    }

    private void resetButton() {
        loginButton.setDisable(false);
        loginButton.setText("Masuk");
    }

    private void updateThemeButton() {
        themeButton.setText(Theme.isDark() ? "Tema terang" : "Tema gelap");
    }
}
