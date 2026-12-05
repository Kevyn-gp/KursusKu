package id.kursusku.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public record Payment(Integer id, int billId, LocalDate date, BigDecimal amount, String method) {
}
