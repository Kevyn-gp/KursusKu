package id.kursusku.controller;

import javafx.scene.control.Label;

/** Kotak peringatan yang dipakai dashboard dan halaman data. */
final class Notices {

    private Notices() {
    }

    /** Peringatan keras berwarna merah. */
    static Label severe(String text) {
        Label notice = create(text);
        notice.getStyleClass().add("notice-severe");
        return notice;
    }

    static Label create(String text) {
        Label notice = new Label("\u26a0  " + text);
        notice.getStyleClass().add("notice");
        notice.setWrapText(true);
        notice.setMaxWidth(Double.MAX_VALUE);
        notice.setMinHeight(Label.USE_PREF_SIZE);
        return notice;
    }
}
