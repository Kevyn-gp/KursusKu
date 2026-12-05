package id.kursusku.util;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.List;
import java.util.Locale;

/** Format tampilan dan pembacaan input (tanggal, jam, uang, nama hari). */
public final class Formats {

    public static final List<String> DAYS =
            List.of("Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu", "Minggu");

    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter DATE_INPUT =
            DateTimeFormatter.ofPattern("d/M/uuuu").withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH.mm");

    private Formats() {
    }

    public static String day(int day) {
        return DAYS.get(day - 1);
    }

    public static String date(LocalDate date) {
        return date == null ? "" : DATE.format(date);
    }

    /** Teks kosong menghasilkan null; teks yang bukan tanggal ditolak. */
    public static LocalDate parseDate(String text, String field) throws ValidationException {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(text.trim(), DATE_INPUT);
        } catch (DateTimeParseException e) {
            throw new ValidationException(field + " tidak valid. Gunakan format hh/bb/tttt, misalnya 05/12/2026.");
        }
    }

    public static String time(LocalTime time) {
        return TIME.format(time);
    }

    /** Menerima "14:00", "14.00", atau "9.30". */
    public static LocalTime parseTime(String text, String field) throws ValidationException {
        String value = text == null ? "" : text.trim();
        if (value.isEmpty()) {
            throw new ValidationException(field + " wajib diisi.");
        }
        if (!value.matches("([01]?\\d|2[0-3])[:.][0-5]\\d")) {
            throw new ValidationException(field + " tidak valid. Gunakan format 24 jam, misalnya 14.00.");
        }
        String[] parts = value.split("[:.]");
        return LocalTime.of(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]));
    }

    /** Skor nilai: angka 0-100 dengan paling banyak dua angka desimal. */
    public static BigDecimal parseScore(String text) throws ValidationException {
        String value = text == null ? "" : text.trim();
        if (value.isEmpty()) {
            throw new ValidationException("Skor wajib diisi.");
        }
        if (!value.matches("\\d{1,3}([.,]\\d{1,2})?")
                || new BigDecimal(value.replace(',', '.')).compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new ValidationException("Skor harus berupa angka 0-100, misalnya 85 atau 85,5.");
        }
        return new BigDecimal(value.replace(',', '.'));
    }

    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MM/uuuu");

    public static String month(YearMonth month) {
        return MONTH.format(month);
    }

    public static YearMonth parseMonth(String text) throws ValidationException {
        String value = text == null ? "" : text.trim();
        if (!value.matches("(0?[1-9]|1[0-2])/\\d{4}")) {
            throw new ValidationException("Periode harus berformat bb/tttt, misalnya 12/2026.");
        }
        String[] parts = value.split("/");
        return YearMonth.of(Integer.parseInt(parts[1]), Integer.parseInt(parts[0]));
    }

    public static String monthName(YearMonth month) {
        return month.format(DateTimeFormatter.ofPattern("MMMM uuuu", Locale.of("id", "ID")));
    }

    public static String money(BigDecimal amount) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.ROOT);
        symbols.setGroupingSeparator('.');
        symbols.setDecimalSeparator(',');
        return (amount.signum() < 0 ? "-Rp" : "Rp") + new DecimalFormat("#,##0.##", symbols).format(amount.abs());
    }

    /** Angka untuk diisikan kembali ke kotak input, tanpa "Rp". */
    public static String moneyInput(BigDecimal amount) {
        return money(amount).substring(2);
    }

    /** Menerima "150000", "150.000", "Rp150.000", atau "150000,50". */
    public static BigDecimal parseMoney(String text, String field) throws ValidationException {
        String value = text == null ? "" : text.trim().replaceFirst("(?i)^rp\\s*", "");
        if (value.isEmpty()) {
            throw new ValidationException(field + " wajib diisi.");
        }
        if (!value.matches("(\\d+|\\d{1,3}(\\.\\d{3})+)(,\\d{1,2})?")) {
            throw new ValidationException(field + " harus berupa angka tidak negatif, misalnya 150000 atau 150.000.");
        }
        BigDecimal amount = new BigDecimal(value.replace(".", "").replace(',', '.'));
        if (amount.compareTo(new BigDecimal("9999999999.99")) > 0) {
            throw new ValidationException(field + " terlalu besar.");
        }
        return amount;
    }
}
