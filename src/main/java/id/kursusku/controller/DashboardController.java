package id.kursusku.controller;

import id.kursusku.model.User;
import id.kursusku.service.Services;
import id.kursusku.util.Animations;
import id.kursusku.util.Navigator;
import id.kursusku.util.Theme;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/** Kerangka utama: menu samping dan area isi halaman. */
public class DashboardController {

    @FXML private StackPane rootPane;
    @FXML private StackPane contentPane;
    @FXML private VBox menuBox;
    @FXML private Region indicator;
    @FXML private Label userLabel;
    @FXML private Button themeButton;
    @FXML private Button homeButton;
    @FXML private Button studentButton;
    @FXML private Button teacherButton;
    @FXML private Button roomButton;
    @FXML private Button courseButton;
    @FXML private Button enrollmentButton;
    @FXML private Button scheduleButton;
    @FXML private Button attendanceButton;
    @FXML private Button gradeButton;
    @FXML private Button financeButton;

    private final Map<Button, Supplier<Node>> pages = new LinkedHashMap<>();
    private User user;
    private Services services;
    private Navigator navigator;
    private Button current;
    private Timeline indicatorMove;

    public void init(User user, Services services, Navigator navigator) {
        this.user = user;
        this.services = services;
        this.navigator = navigator;
        userLabel.setText("Masuk sebagai " + user.name());
        updateThemeButton();

        pages.put(homeButton, this::homePage);
        pages.put(studentButton, () -> new StudentPage(services).open(rootPane));
        pages.put(teacherButton, () -> new TeacherPage(services.teachers()).open(rootPane));
        pages.put(roomButton, () -> new RoomPage(services.rooms()).open(rootPane));
        pages.put(courseButton, () -> new CoursePage(services.courses()).open(rootPane));
        pages.put(enrollmentButton, () -> new EnrollmentPage(services).open(rootPane));
        pages.put(scheduleButton, () -> new SchedulePage(services).open(rootPane));
        pages.put(attendanceButton, () -> new AttendancePage(services).open(rootPane));
        pages.put(gradeButton, () -> new GradePage(services).open(rootPane));
        pages.put(financeButton, () -> FinancePage.create(services, rootPane));

        // Penanda menu mengikuti posisi tombol setelah tata letak dihitung. Yang dipantau posisi tata letak,
        // bukan bounds, agar efek membesar saat disorot tidak memotong animasi geser.
        menuBox.getChildren().forEach(node -> {
            Button button = (Button) node;
            button.layoutYProperty().addListener((observable, old, y) -> followCurrent(button));
            button.heightProperty().addListener((observable, old, height) -> followCurrent(button));
            Animations.hoverLift(button, 1.025);
        });
        open(homeButton);
    }

    @FXML
    private void handleMenu(ActionEvent event) {
        open((Button) event.getSource());
    }

    @FXML
    private void handleTheme() {
        navigator.toggleTheme();
        updateThemeButton();
    }

    @FXML
    private void handleLogout() {
        navigator.showLogin();
    }

    private void open(Button button) {
        open(button, pages.get(button).get());
    }

    private void open(Button button, Node page) {
        if (current != null) {
            current.getStyleClass().remove("active");
        }
        current = button;
        button.getStyleClass().add("active");
        placeIndicator(true);
        contentPane.getChildren().setAll(page);
        Animations.fadeUp(page, 0);
    }

    private void followCurrent(Button button) {
        if (button == current) {
            placeIndicator(false);
        }
    }

    /** Memindahkan penanda ke menu aktif, meluncur jika animate true. */
    private void placeIndicator(boolean animate) {
        if (current == null || current.getHeight() <= 0) {
            return;
        }
        if (indicatorMove != null) {
            indicatorMove.stop();
        }
        double y = current.getLayoutY();
        indicator.setPrefHeight(current.getHeight());
        indicator.autosize();
        if (!animate) {
            indicator.setTranslateY(y);
            return;
        }
        indicatorMove = new Timeline(new KeyFrame(Duration.millis(260),
                new KeyValue(indicator.translateYProperty(), y, Interpolator.SPLINE(0.2, 0.8, 0.2, 1.0))));
        indicatorMove.play();
    }

    private Node homePage() {
        return HomePage.create(services.overview(), user.name(), this::follow);
    }

    private void follow(HomePage.Link link) {
        switch (link) {
            case STUDENTS -> open(studentButton);
            case ATTENDANCE -> open(attendanceButton);
            case BILLS -> openFinance(FinancePage.Tab.BILLS);
            case ARREARS -> openFinance(FinancePage.Tab.ARREARS);
            case EXPENSES -> openFinance(FinancePage.Tab.EXPENSES);
            case REPORT -> openFinance(FinancePage.Tab.REPORT);
        }
    }

    private void openFinance(FinancePage.Tab tab) {
        open(financeButton, FinancePage.create(services, rootPane, tab));
    }

    private void updateThemeButton() {
        themeButton.setText(Theme.isDark() ? "Tema terang" : "Tema gelap");
    }
}
