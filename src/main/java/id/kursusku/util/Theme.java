package id.kursusku.util;

import javafx.scene.Parent;

import java.util.Objects;
import java.util.prefs.Preferences;

/** Tema abu terang dan abu gelap. Pilihan terakhir diingat per pengguna Windows. */
public final class Theme {

    private static final String KEY = "dark";
    private static final Preferences PREFS = Preferences.userRoot().node("id/kursusku");

    private static boolean dark = PREFS.getBoolean(KEY, false);

    private Theme() {
    }

    public static boolean isDark() {
        return dark;
    }

    public static void toggle() {
        dark = !dark;
        PREFS.putBoolean(KEY, dark);
    }

    public static String stylesheet() {
        return Objects.requireNonNull(Theme.class.getResource("/css/app.css")).toExternalForm();
    }

    public static void apply(Parent node) {
        node.getStyleClass().removeAll("theme-light", "theme-dark");
        node.getStyleClass().add(dark ? "theme-dark" : "theme-light");
    }
}
