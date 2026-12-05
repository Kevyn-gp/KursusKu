package id.kursusku.model;

import java.math.BigDecimal;

/** Satu baris tabel kelas. type: reguler, intensif, atau privat. */
public record Course(Integer id, String name, String type, BigDecimal monthlyFee) {
}
