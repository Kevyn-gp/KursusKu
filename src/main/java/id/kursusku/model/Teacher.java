package id.kursusku.model;

import java.math.BigDecimal;

public record Teacher(Integer id, String name, String contact, BigDecimal ratePerMeeting, boolean active) {
}
