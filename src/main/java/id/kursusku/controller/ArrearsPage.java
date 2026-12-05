package id.kursusku.controller;

import id.kursusku.model.Arrears;
import id.kursusku.service.BillService;
import id.kursusku.util.Async;
import id.kursusku.util.DbErrors;
import id.kursusku.util.Formats;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.function.Function;

/** Daftar murid yang menunggak beserta tingkat peringatannya. */
final class ArrearsPage {

    private ArrearsPage() {
    }

    static Node create(BillService service) {
        Label title = new Label("Tunggakan");
        title.getStyleClass().add("title");
        Label summary = new Label("Memuat...");
        summary.getStyleClass().add("muted");

        TableView<Arrears> table = new TableView<>();
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        table.setPlaceholder(new Label("Memuat data..."));
        column(table, "Murid", 150, Arrears::studentName);
        column(table, "Kontak", 120, a -> a.contact() == null ? "-" : a.contact());
        column(table, "Tagihan", 60, a -> String.valueOf(a.billCount()));
        column(table, "Total", 100, a -> Formats.money(a.total()));
        column(table, "Jatuh tempo terlama", 130, a -> Formats.date(a.oldestDue()));
        column(table, "Peringatan", 170, a -> a.severe() ? "KERAS: lebih dari 2 bulan" : "Lewat jatuh tempo");
        table.setRowFactory(view -> new TableRow<>() {
            @Override
            protected void updateItem(Arrears item, boolean empty) {
                super.updateItem(item, empty);
                getStyleClass().remove("severe");
                if (!empty && item != null && item.severe()) {
                    getStyleClass().add("severe");
                }
            }
        });

        VBox card = new VBox(table);
        card.getStyleClass().addAll("card", "table-card");
        VBox.setVgrow(table, Priority.ALWAYS);
        VBox.setVgrow(card, Priority.ALWAYS);
        VBox page = new VBox(8, title, summary, card);
        page.setPadding(new Insets(16, 20, 20, 20));

        Async.run(() -> service.arrears(LocalDate.now()), rows -> {
            table.getItems().setAll(rows);
            table.setPlaceholder(new Label("Tidak ada tunggakan."));
            BigDecimal total = rows.stream().map(Arrears::total).reduce(BigDecimal.ZERO, BigDecimal::add);
            summary.setText(rows.size() + " murid menunggak, total " + Formats.money(total));
        }, error -> {
            table.setPlaceholder(new Label("Data tidak bisa dimuat."));
            summary.setText(DbErrors.message(error));
        });
        return page;
    }

    private static void column(TableView<Arrears> table, String header, double width,
                               Function<Arrears, String> value) {
        TableColumn<Arrears, String> column = new TableColumn<>(header);
        column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(value.apply(cell.getValue())));
        column.setPrefWidth(width);
        column.setReorderable(false);
        column.setSortable(false);
        table.getColumns().add(column);
    }
}
