package id.kursusku.util;

/** Input atau aturan data tidak terpenuhi. Pesannya langsung ditampilkan ke admin. */
public class ValidationException extends Exception {

    public ValidationException(String message) {
        super(message);
    }
}
