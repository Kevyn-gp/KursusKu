package id.kursusku.util;

public final class Validator {

    private Validator() {
    }

    /** Mengembalikan teks yang sudah dirapikan. */
    public static String required(String value, String field, int maxLength) throws ValidationException {
        String text = value == null ? "" : value.strip();
        if (text.isEmpty()) {
            throw new ValidationException(field + " wajib diisi.");
        }
        if (text.length() > maxLength) {
            throw new ValidationException(field + " maksimal " + maxLength + " karakter.");
        }
        return text;
    }

    /** Kontak boleh kosong (menjadi null). Jika diisi: nomor telepon atau email. */
    public static String contact(String value) throws ValidationException {
        String text = value == null ? "" : value.strip();
        if (text.isEmpty()) {
            return null;
        }
        boolean phone = text.matches("\\+?[0-9][0-9 \\-]{6,18}[0-9]");
        boolean email = text.length() <= 100 && text.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");
        if (!phone && !email) {
            throw new ValidationException("Kontak harus berupa nomor telepon (8-20 angka) atau alamat email.");
        }
        return text;
    }

    public static <T> T chosen(T value, String field) throws ValidationException {
        if (value == null) {
            throw new ValidationException(field + " wajib dipilih.");
        }
        return value;
    }
}
