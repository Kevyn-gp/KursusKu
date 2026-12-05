package id.kursusku.util;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class InputTest {

    @Test
    void money() throws ValidationException {
        assertEquals(new BigDecimal("150000"), Formats.parseMoney("150000", "x"));
        assertEquals(new BigDecimal("150000"), Formats.parseMoney("Rp150.000", "x"));
        assertEquals(new BigDecimal("1250000.50"), Formats.parseMoney("1.250.000,50", "x"));
        assertEquals("Rp1.250.000", Formats.money(new BigDecimal("1250000.00")));
        for (String bad : new String[]{"", "-1", "abc", "1.50", "15,000", "10000000000"}) {
            assertThrows(ValidationException.class, () -> Formats.parseMoney(bad, "x"), bad);
        }
    }

    @Test
    void score() throws ValidationException {
        assertEquals(new BigDecimal("85.5"), Formats.parseScore("85,5"));
        assertEquals(new BigDecimal("100"), Formats.parseScore("100"));
        for (String bad : new String[]{"", "101", "-1", "abc", "85,555"}) {
            assertThrows(ValidationException.class, () -> Formats.parseScore(bad), bad);
        }
    }

    @Test
    void time() throws ValidationException {
        assertEquals(LocalTime.of(14, 0), Formats.parseTime("14.00", "x"));
        assertEquals(LocalTime.of(9, 30), Formats.parseTime(" 9:30 ", "x"));
        for (String bad : new String[]{"", "24.00", "14", "14.60", "dua"}) {
            assertThrows(ValidationException.class, () -> Formats.parseTime(bad, "x"), bad);
        }
    }

    @Test
    void date() throws ValidationException {
        assertEquals(LocalDate.of(2026, 12, 5), Formats.parseDate("05/12/2026", "x"));
        assertNull(Formats.parseDate("  ", "x"));
        assertThrows(ValidationException.class, () -> Formats.parseDate("31/02/2026", "x"));
        assertThrows(ValidationException.class, () -> Formats.parseDate("2026-12-05", "x"));
    }

    @Test
    void textAndContact() throws ValidationException {
        assertEquals("Ani", Validator.required("  Ani ", "Nama", 100));
        assertThrows(ValidationException.class, () -> Validator.required("   ", "Nama", 100));
        assertThrows(ValidationException.class, () -> Validator.required("abcd", "Nama", 3));
        assertNull(Validator.contact(""));
        assertEquals("0812-0000-0001", Validator.contact("0812-0000-0001"));
        assertEquals("a@b.com", Validator.contact("a@b.com"));
        assertThrows(ValidationException.class, () -> Validator.contact("abc"));
        assertThrows(ValidationException.class, () -> Validator.contact("123"));
    }
}
