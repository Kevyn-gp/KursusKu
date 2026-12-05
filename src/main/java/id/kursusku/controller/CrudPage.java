package id.kursusku.controller;

import id.kursusku.util.Animations;
import id.kursusku.util.Async;
import id.kursusku.util.DbErrors;
import id.kursusku.util.Formats;
import id.kursusku.util.Navigator;
import id.kursusku.util.Theme;
import id.kursusku.util.ValidationException;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Control;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Perilaku bersama halaman data: tabel, pencarian, form tambah/ubah, simpan, dan hapus.
 *
 * @param <T> jenis data pada tabel
 */
public abstract class CrudPage<T> {

    /** Aksi database yang sudah siap dijalankan di luar UI thread. */
    @FunctionalInterface
    protected interface Action {
        void run() throws Exception;
    }

    /** Pilihan pada combo box. */
    protected record Option(int id, String label) {
        @Override
        public String toString() {
            return label;
        }
    }

    @FXML private Label titleLabel;
    @FXML private Label subtitleLabel;
    @FXML private Label countLabel;
    @FXML private Label errorLabel;
    @FXML private VBox noticeBox;
    @FXML private Label formTitleLabel;
    @FXML private TextField searchField;
    @FXML private TableView<T> table;
    @FXML private VBox formBox;
    @FXML private Button saveButton;
    @FXML private Button newButton;
    @FXML private Button deleteButton;

    private final ObservableList<T> items = FXCollections.observableArrayList();
    private final FilteredList<T> filtered = new FilteredList<>(items);
    private StackPane toastHost;
    private T selected;

    /** Memuat FXML bersama dan mengembalikan tampilan halaman. */
    public Parent open(StackPane toastHost) {
        this.toastHost = toastHost;
        FXMLLoader loader = Navigator.loader("crud.fxml");
        loader.setController(this);
        Parent view = Navigator.load(loader);

        noticeBox.managedProperty().bind(noticeBox.visibleProperty());
        noticeBox.setVisible(false);
        titleLabel.setText(title());
        subtitleLabel.setText(subtitle());
        buildColumns();
        buildForm();
        // Tempat pesan error hanya muncul saat ada isinya.
        errorLabel.managedProperty().bind(errorLabel.textProperty().isNotEmpty());

        table.setItems(filtered);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        table.setPlaceholder(new Label("Memuat data..."));
        table.getSelectionModel().selectedItemProperty().addListener((observable, old, item) -> {
            if (item != null) {
                edit(item);
            }
        });
        searchField.textProperty().addListener((observable, old, text) -> applySearch(text));
        Animations.hoverLift(saveButton, 1.02);

        edit(null);
        reload();
        return view;
    }

    protected abstract String title();

    protected abstract String subtitle();

    /** Nama data dalam bahasa Indonesia, misalnya "murid". */
    protected abstract String entityName();

    /** Dipanggil sekali; tambahkan kolom dengan {@link #column}. */
    protected abstract void buildColumns();

    /** Dipanggil sekali; tambahkan input dengan {@link #field}. */
    protected abstract void buildForm();

    /** Dijalankan di luar UI thread. Pilihan combo box boleh diambil di sini juga. */
    protected abstract List<T> fetch() throws Exception;

    /** Dijalankan di UI thread setelah {@link #fetch}. */
    protected void applyOptions() {
    }

    /** Mengisi form. item null berarti form kosong untuk data baru. */
    protected abstract void fill(T item);

    /** Membaca form (UI thread) lalu mengembalikan aksi simpan. current null berarti data baru. */
    protected abstract Action prepareSave(T current) throws ValidationException;

    protected abstract Action prepareDelete(T item);

    protected abstract String describe(T item);

    protected String formTitle(T item) {
        return (item == null ? "Tambah " : "Ubah ") + entityName();
    }

    protected String saveLabel(T item) {
        return item == null ? "Tambah" : "Simpan perubahan";
    }

    /** Pesan setelah simpan berhasil; item null berarti data baru. */
    protected String savedMessage(T item) {
        return item == null ? "Data " + entityName() + " ditambahkan" : "Perubahan " + entityName() + " disimpan";
    }

    /** Menampilkan peringatan di atas tabel; daftar kosong menyembunyikannya. */
    protected void showNotices(List<String> notices) {
        noticeBox.getChildren().setAll(notices.stream().map(Notices::create).toList());
        noticeBox.setVisible(!notices.isEmpty());
    }

    protected void column(String header, double width, Function<T, String> value) {
        TableColumn<T, String> column = new TableColumn<>(header);
        column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(value.apply(cell.getValue())));
        column.setPrefWidth(width);
        column.setMinWidth(width * 0.8);
        column.setReorderable(false);
        column.setSortable(false);
        table.getColumns().add(column);
    }

    protected <N extends Node> N field(String label, N input) {
        Label caption = new Label(label);
        caption.getStyleClass().add("field-label");
        if (input instanceof Control control) {
            control.setMaxWidth(Double.MAX_VALUE);
        }
        if (input instanceof ComboBox<?> box) {
            keepPrompt(box);
        }
        formBox.getChildren().addAll(caption, input);
        return input;
    }

    /** JavaFX tidak menampilkan lagi teks petunjuk setelah pilihan dikosongkan; ini memperbaikinya. */
    private static <V> void keepPrompt(ComboBox<V> box) {
        box.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(V item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? box.getPromptText() : item.toString());
            }
        });
    }

    protected <N extends Node> N extra(N node) {
        formBox.getChildren().add(node);
        return node;
    }

    protected static TextField textField(String prompt) {
        TextField field = new TextField();
        field.setPromptText(prompt);
        return field;
    }

    protected static DatePicker datePicker() {
        DatePicker picker = new DatePicker();
        picker.setPromptText("hh/bb/tttt");
        picker.setConverter(new StringConverter<>() {
            @Override
            public String toString(LocalDate date) {
                return Formats.date(date);
            }

            @Override
            public LocalDate fromString(String text) {
                try {
                    return Formats.parseDate(text, "Tanggal");
                } catch (ValidationException e) {
                    return picker.getValue();
                }
            }
        });
        return picker;
    }

    /** Dibaca dari teksnya agar ketikan yang salah tidak diam-diam diabaikan. */
    protected static LocalDate readDate(DatePicker picker, String label) throws ValidationException {
        LocalDate date = Formats.parseDate(picker.getEditor().getText(), label);
        picker.setValue(date);
        return date;
    }

    protected static void setDate(DatePicker picker, LocalDate date) {
        picker.setValue(date);
        picker.getEditor().setText(Formats.date(date));
    }

    /** Mengganti isi combo box tanpa menghilangkan pilihan yang sedang aktif. */
    protected static void setOptions(ComboBox<Option> box, List<Option> options) {
        Option current = box.getValue();
        box.getItems().setAll(options);
        if (current != null) {
            select(box, current.id());
        }
    }

    protected static void select(ComboBox<Option> box, Integer id) {
        box.setValue(id == null ? null : box.getItems().stream()
                .filter(option -> option.id() == id)
                .findFirst().orElse(null));
    }

    @FXML
    private void handleSave() {
        errorLabel.setText("");
        Action action;
        try {
            action = prepareSave(selected);
        } catch (ValidationException e) {
            showError(e);
            return;
        }
        T item = selected;
        perform(action, () -> savedMessage(item));
    }

    @FXML
    private void handleNew() {
        table.getSelectionModel().clearSelection();
        edit(null);
        Animations.stagger(formBox.getChildren());
    }

    @FXML
    private void handleDelete() {
        if (selected == null) {
            return;
        }
        if (confirm("Hapus " + entityName() + "?", describe(selected) + " akan dihapus permanen.")) {
            errorLabel.setText("");
            perform(prepareDelete(selected), () -> "Data " + entityName() + " dihapus");
        }
    }

    protected boolean confirm(String header, String text) {
        ButtonType yes = new ButtonType("Hapus", ButtonBar.ButtonData.OK_DONE);
        ButtonType no = new ButtonType("Batal", ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert alert = new Alert(Alert.AlertType.NONE, text, yes, no);
        alert.setTitle("Hapus data");
        alert.setHeaderText(header);
        alert.initOwner(table.getScene().getWindow());
        alert.getDialogPane().getStylesheets().add(Theme.stylesheet());
        Theme.apply(alert.getDialogPane());
        return alert.showAndWait().filter(yes::equals).isPresent();
    }

    /** Menjalankan aksi database, lalu mengosongkan form dan memuat ulang tabel. */
    protected void perform(Action action, Supplier<String> successMessage) {
        setBusy(true);
        Async.run(() -> {
            action.run();
            return null;
        }, ignored -> {
            setBusy(false);
            table.getSelectionModel().clearSelection();
            edit(null);
            Animations.toast(toastHost, successMessage.get());
            reload();
        }, error -> {
            setBusy(false);
            showError(error);
        });
    }

    private void reload() {
        Async.run(this::fetch, rows -> {
            applyOptions();
            items.setAll(rows);
            table.setPlaceholder(new Label("Belum ada data."));
            updateCount();
            Animations.fadeUp(table, 0);
        }, error -> {
            table.setPlaceholder(new Label("Data tidak bisa dimuat."));
            showError(error);
        });
    }

    private void edit(T item) {
        selected = item;
        errorLabel.setText("");
        fill(item);
        formTitleLabel.setText(formTitle(item));
        saveButton.setText(saveLabel(item));
        deleteButton.setDisable(item == null);
    }

    protected void showError(Throwable error) {
        errorLabel.setText(DbErrors.message(error));
        Animations.shake(errorLabel);
    }

    private void setBusy(boolean busy) {
        saveButton.setDisable(busy);
        newButton.setDisable(busy);
        deleteButton.setDisable(busy || selected == null);
        table.setDisable(busy);
    }

    private void applySearch(String text) {
        String needle = text.trim().toLowerCase(Locale.ROOT);
        filtered.setPredicate(item -> needle.isEmpty() || table.getColumns().stream()
                .anyMatch(column -> String.valueOf(column.getCellData(item))
                        .toLowerCase(Locale.ROOT).contains(needle)));
        updateCount();
    }

    private void updateCount() {
        countLabel.setText(filtered.size() + " dari " + items.size() + " data");
    }
}
