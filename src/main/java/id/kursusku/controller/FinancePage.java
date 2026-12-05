package id.kursusku.controller;

import id.kursusku.service.Services;
import id.kursusku.util.Animations;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.function.Supplier;

/** Menu Keuangan dengan tab Tagihan, Tunggakan, Pengeluaran, dan Laporan. */
final class FinancePage {

    private FinancePage() {
    }

    /** Urutannya sama dengan urutan tombol tab. */
    enum Tab { BILLS, ARREARS, EXPENSES, REPORT }

    static Node create(Services services, StackPane toastHost) {
        return create(services, toastHost, Tab.BILLS);
    }

    static Node create(Services services, StackPane toastHost, Tab initial) {
        StackPane content = new StackPane();
        ToggleGroup group = new ToggleGroup();
        HBox tabs = new HBox(8,
                tab("Tagihan", group, content, () -> new BillPage(services.bills()).open(toastHost)),
                tab("Tunggakan", group, content, () -> ArrearsPage.create(services.bills())),
                tab("Pengeluaran", group, content, () -> new ExpensePage(services.expenses()).open(toastHost)),
                tab("Laporan", group, content, () -> ReportPage.create(services.expenses())));
        tabs.setPadding(new Insets(14, 20, 0, 20));
        ((ToggleButton) tabs.getChildren().get(initial.ordinal())).fire();
        VBox page = new VBox(tabs, content);
        VBox.setVgrow(content, Priority.ALWAYS);
        return page;
    }

    private static ToggleButton tab(String name, ToggleGroup group, StackPane content, Supplier<Node> page) {
        ToggleButton button = new ToggleButton(name);
        button.getStyleClass().add("tab-button");
        button.setToggleGroup(group);
        button.setOnAction(event -> {
            // Tab aktif tidak bisa dimatikan; menekannya lagi memuat ulang datanya.
            button.setSelected(true);
            Node view = page.get();
            content.getChildren().setAll(view);
            Animations.fadeUp(view, 0);
        });
        return button;
    }
}
