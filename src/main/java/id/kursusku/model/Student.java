package id.kursusku.model;

import java.time.LocalDate;

public record Student(Integer id, String name, String contact, LocalDate registeredOn, boolean active) {
}
