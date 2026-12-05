package id.kursusku.model;

public enum BillStatus {
    PAID("Lunas"), NOT_DUE("Belum jatuh tempo"), OVERDUE("Menunggak");

    private final String label;

    BillStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
