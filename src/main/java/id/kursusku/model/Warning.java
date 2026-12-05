package id.kursusku.model;

/** Satu peringatan di dashboard, beserta halaman tempat menindaklanjutinya. */
public record Warning(boolean severe, String text, Target target) {

    public enum Target { BILLS, ARREARS, ATTENDANCE, EXPENSES }
}
