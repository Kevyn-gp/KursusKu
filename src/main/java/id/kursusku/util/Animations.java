package id.kursusku.util;

import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.PauseTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.SequentialTransition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;

import java.util.List;

/** Kumpulan animasi singkat yang dipakai di seluruh aplikasi. */
public final class Animations {

    private static final Interpolator EASE_OUT = Interpolator.SPLINE(0.2, 0.8, 0.2, 1.0);

    private Animations() {
    }

    /** Muncul sambil naik sedikit. */
    public static void fadeUp(Node node, double delayMillis) {
        node.setOpacity(0);
        node.setTranslateY(18);
        FadeTransition fade = new FadeTransition(Duration.millis(320), node);
        fade.setToValue(1);
        TranslateTransition move = new TranslateTransition(Duration.millis(380), node);
        move.setToY(0);
        move.setInterpolator(EASE_OUT);
        ParallelTransition both = new ParallelTransition(fade, move);
        both.setDelay(Duration.millis(delayMillis));
        both.play();
    }

    /** Elemen muncul bergantian. */
    public static void stagger(List<? extends Node> nodes) {
        for (int i = 0; i < nodes.size(); i++) {
            fadeUp(nodes.get(i), 60.0 * i);
        }
    }

    /** Sedikit membesar saat kursor berada di atasnya. */
    public static void hoverLift(Node node, double scale) {
        ScaleTransition grow = new ScaleTransition(Duration.millis(140), node);
        node.hoverProperty().addListener((observable, was, hovering) -> {
            grow.stop();
            grow.setToX(hovering ? scale : 1);
            grow.setToY(hovering ? scale : 1);
            grow.playFromStart();
        });
    }

    /** Goyang pendek sebagai tanda input ditolak. */
    public static void shake(Node node) {
        TranslateTransition shake = new TranslateTransition(Duration.millis(55), node);
        shake.setFromX(-8);
        shake.setByX(16);
        shake.setCycleCount(6);
        shake.setAutoReverse(true);
        shake.setOnFinished(event -> node.setTranslateX(0));
        shake.playFromStart();
    }

    /** Notifikasi kecil yang masuk dari bawah lalu menghilang. */
    public static void toast(StackPane host, String message) {
        Label toast = new Label(message);
        toast.getStyleClass().add("toast");
        toast.setMouseTransparent(true);
        StackPane.setAlignment(toast, Pos.BOTTOM_CENTER);
        StackPane.setMargin(toast, new Insets(0, 0, 24, 0));
        host.getChildren().add(toast);

        toast.setOpacity(0);
        toast.setTranslateY(30);
        FadeTransition in = new FadeTransition(Duration.millis(220), toast);
        in.setToValue(1);
        TranslateTransition up = new TranslateTransition(Duration.millis(300), toast);
        up.setToY(0);
        up.setInterpolator(EASE_OUT);
        FadeTransition out = new FadeTransition(Duration.millis(300), toast);
        out.setToValue(0);

        SequentialTransition sequence = new SequentialTransition(
                new ParallelTransition(in, up), new PauseTransition(Duration.seconds(2)), out);
        sequence.setOnFinished(event -> host.getChildren().remove(toast));
        sequence.play();
    }
}
