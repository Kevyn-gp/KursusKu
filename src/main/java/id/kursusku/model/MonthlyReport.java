package id.kursusku.model;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

/** Laporan satu bulan berdasarkan uang yang benar-benar diterima dan dikeluarkan. */
public record MonthlyReport(YearMonth month, BigDecimal registrationRevenue, BigDecimal sppRevenue,
                            List<CategoryTotal> expenses) {

    public BigDecimal revenue() {
        return registrationRevenue.add(sppRevenue);
    }

    public BigDecimal totalExpense() {
        return expenses.stream().map(CategoryTotal::total).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal profit() {
        return revenue().subtract(totalExpense());
    }
}
