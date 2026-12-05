package id.kursusku.controller;

import id.kursusku.model.MonthlyReport;
import id.kursusku.model.Overview;
import id.kursusku.model.Warning;
import id.kursusku.service.OverviewService;
import id.kursusku.util.Animations;
import id.kursusku.util.Async;
import id.kursusku.util.DbErrors;
import id.kursusku.util.Formats;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.function.Consumer;

/** Dashboard: ringkasan bulan berjalan dan semua peringatan. Kartu dan peringatan bisa diklik. */
final class HomePage {

    /** Halaman tujuan saat kartu atau peringatan diklik. */
    enum Link { STUDENTS, ATTENDANCE, BILLS, ARREARS, EXPENSES, REPORT }

    private final Consumer<Link> navigate;
    private final VBox result = new VBox(14);

    private HomePage(Consumer<Link> navigate) {
        this.navigate = navigate;
    }

    static Node create(OverviewService service, String userName, Consumer<Link> navigate) {
        return new HomePage(navigate).build(service, userName);
    }

    private Node build(OverviewService service, String userName) {
        LocalDate today = LocalDate.now();
        Label title = new Label("Halo, " + userName);
        title.getStyleClass().add("title");
        Label subtitle = muted("Ringkasan " + Formats.monthName(YearMonth.from(today)));

        result.getChildren().setAll(muted("Memuat ringkasan..."));
        VBox page = new VBox(6, title, subtitle, result);
        VBox.setMargin(result, new Insets(10, 0, 0, 0));
        page.setPadding(new Insets(20, 24, 24, 24));
        Async.run(() -> service.overview(today), this::show,
                error -> result.getChildren().setAll(Notices.create(DbErrors.message(error))));
        ScrollPane scroll = new ScrollPane(page);
        scroll.setFitToWidth(true);
        return scroll;
    }

    private void show(Overview overview) {
        MonthlyReport report = overview.report();
        boolean loss = report.profit().signum() < 0;
        GridPane cards = new GridPane(12, 12);
        for (int i = 0; i < 3; i++) {
            ColumnConstraints column = new ColumnConstraints();
            column.setPercentWidth(100.0 / 3);
            cards.getColumnConstraints().add(column);
        }
        cards.addRow(0,
                card("Omset bulan ini", Formats.money(report.revenue()), "Uang yang diterima",
                        false, Link.REPORT),
                card("Pengeluaran bulan ini", Formats.money(report.totalExpense()), "Termasuk honor dibayar",
                        false, Link.EXPENSES),
                card(loss ? "Rugi bulan ini" : "Laba bulan ini", Formats.money(report.profit()),
                        "Omset dikurangi pengeluaran", loss, Link.REPORT));
        cards.addRow(1,
                card("Murid aktif", String.valueOf(overview.activeStudents()),
                        overview.newStudents() + " baru bulan ini", false, Link.STUDENTS),
                card("Pertemuan bulan ini", String.valueOf(overview.meetingsHeld()),
                        overview.meetingsCancelled() + " batal", false, Link.ATTENDANCE),
                card("Total tunggakan", Formats.money(overview.arrearsTotal()),
                        overview.studentsInArrears() + " murid", overview.studentsInArrears() > 0, Link.ARREARS));

        Label heading = new Label("Peringatan (" + overview.warnings().size() + ")");
        heading.getStyleClass().add("subtitle");
        VBox warnings = new VBox(6);
        overview.warnings().forEach(w -> warnings.getChildren().add(notice(w)));
        if (overview.warnings().isEmpty()) {
            warnings.getChildren().add(muted("Tidak ada peringatan. Semua beres."));
        }
        VBox.setMargin(heading, new Insets(8, 0, 0, 0));
        result.getChildren().setAll(cards, heading, warnings);
        Animations.stagger(cards.getChildren());
        Animations.stagger(warnings.getChildren());
    }

    private Node card(String name, String value, String detail, boolean bad, Link link) {
        Label amount = new Label(value);
        amount.getStyleClass().add("title");
        if (bad) {
            amount.getStyleClass().add("error");
        }
        VBox card = new VBox(4, muted(name), amount, muted(detail));
        card.getStyleClass().addAll("card", "tile");
        card.setOnMouseClicked(event -> navigate.accept(link));
        Animations.hoverLift(card, 1.03);
        // Pembungkus dipakai untuk animasi masuk, kartunya untuk efek hover.
        StackPane wrapper = new StackPane(card);
        GridPane.setHgrow(wrapper, Priority.ALWAYS);
        return wrapper;
    }

    private Node notice(Warning warning) {
        Label notice = warning.severe() ? Notices.severe(warning.text()) : Notices.create(warning.text());
        notice.getStyleClass().add("clickable");
        notice.setOnMouseClicked(event -> navigate.accept(switch (warning.target()) {
            case BILLS -> Link.BILLS;
            case ARREARS -> Link.ARREARS;
            case ATTENDANCE -> Link.ATTENDANCE;
            case EXPENSES -> Link.EXPENSES;
        }));
        return new StackPane(notice);
    }

    private static Label muted(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("muted");
        label.setWrapText(true);
        return label;
    }
}
