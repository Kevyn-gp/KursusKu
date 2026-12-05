package id.kursusku.controller;

import id.kursusku.model.CategoryTotal;
import id.kursusku.model.MonthlyReport;
import id.kursusku.service.ExpenseService;
import id.kursusku.util.Animations;
import id.kursusku.util.Async;
import id.kursusku.util.DbErrors;
import id.kursusku.util.Formats;
import id.kursusku.util.ValidationException;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

/** Laporan bulanan: omset, pengeluaran, dan laba. */
final class ReportPage {

    private final ExpenseService service;
    private final TextField period = new TextField();
    private final VBox result = new VBox(14);
    private YearMonth month = YearMonth.now();

    private ReportPage(ExpenseService service) {
        this.service = service;
    }

    static Node create(ExpenseService service) {
        return new ReportPage(service).build();
    }

    private Node build() {
        Label title = new Label("Laporan bulanan");
        title.getStyleClass().add("title");
        Button previous = new Button("◀");
        Button next = new Button("▶");
        previous.setOnAction(event -> load(month.minusMonths(1)));
        next.setOnAction(event -> load(month.plusMonths(1)));
        period.setPrefWidth(90);
        period.setAlignment(Pos.CENTER);
        period.setOnAction(event -> {
            try {
                load(Formats.parseMonth(period.getText()));
            } catch (ValidationException e) {
                showMessage(e.getMessage());
            }
        });
        Region space = new Region();
        HBox.setHgrow(space, Priority.ALWAYS);
        HBox header = new HBox(8, title, space, previous, period, next);
        header.setAlignment(Pos.CENTER_LEFT);

        VBox page = new VBox(14, header, result);
        page.setPadding(new Insets(16, 20, 20, 20));
        ScrollPane scroll = new ScrollPane(page);
        scroll.setFitToWidth(true);
        load(month);
        return scroll;
    }

    private void load(YearMonth wanted) {
        month = wanted;
        period.setText(Formats.month(wanted));
        showMessage("Menghitung...");
        Async.run(() -> service.report(wanted), report -> {
            if (wanted.equals(month)) {
                show(report);
            }
        }, error -> showMessage(DbErrors.message(error)));
    }

    private void show(MonthlyReport report) {
        HBox totals = new HBox(14,
                stat("Omset", report.revenue(), false),
                stat("Pengeluaran", report.totalExpense(), false),
                stat(report.profit().signum() < 0 ? "Rugi" : "Laba", report.profit(), report.profit().signum() < 0));

        Label name = new Label("Rincian " + Formats.monthName(report.month()));
        name.getStyleClass().add("subtitle");
        VBox details = new VBox(8, name,
                section("Omset (uang yang diterima)"),
                line("SPP", report.sppRevenue()),
                line("Biaya pendaftaran", report.registrationRevenue()),
                section("Pengeluaran"));
        List<CategoryTotal> expenses = report.expenses();
        expenses.forEach(e -> details.getChildren().add(line(e.category(), e.total())));
        if (expenses.isEmpty()) {
            details.getChildren().add(section("Belum ada pengeluaran."));
        }
        details.getStyleClass().add("card");
        details.setPadding(new Insets(16));

        result.getChildren().setAll(totals, details);
        Animations.stagger(result.getChildren());
    }

    private static Node stat(String name, BigDecimal value, boolean negative) {
        Label caption = new Label(name);
        caption.getStyleClass().add("muted");
        Label amount = new Label(Formats.money(value));
        amount.getStyleClass().add("title");
        if (negative) {
            amount.getStyleClass().add("error");
        }
        VBox card = new VBox(6, caption, amount);
        card.getStyleClass().add("card");
        card.setPadding(new Insets(16));
        card.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(card, Priority.ALWAYS);
        return card;
    }

    private static Node line(String name, BigDecimal value) {
        Region space = new Region();
        HBox.setHgrow(space, Priority.ALWAYS);
        return new HBox(new Label(name), space, new Label(Formats.money(value)));
    }

    private static Label section(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("muted");
        return label;
    }

    private void showMessage(String text) {
        result.getChildren().setAll(section(text));
    }
}
