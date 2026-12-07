package ua.conference.model;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.Objects;

public record Venue(
        @NotBlank(message = "Код майданчика не може бути порожнім")
        @Pattern(regexp = "^[A-Z0-9-]+$", message = "Код майданчика має містити лише великі латинські літери, цифри та дефіс")
        @Size(max = 30, message = "Код майданчика не може містити понад 30 символів")
        String venueCode,
        @NotBlank(message = "Назва майданчика не може бути порожньою")
        @Size(min = 2, max = 100, message = "Назва майданчика має містити від 2 до 100 символів")
        String name,
        @Positive(message = "Місткість має бути більшою за нуль")
        @Max(value = 100000, message = "Місткість не може перевищувати 100000")
        int capacity) implements Comparable<Venue> {
    public Venue {
        venueCode = trimIfPresent(venueCode);
        name = trimIfPresent(name);
    }

    private static String trimIfPresent(String value) {
        return value == null ? null : value.trim();
    }

    @Override
    public int compareTo(Venue other) {
        Venue checkedOther = Objects.requireNonNull(other, "Other venue must not be null");
        if (venueCode == null) {
            return checkedOther.venueCode == null ? 0 : -1;
        }
        return checkedOther.venueCode == null ? 1 : venueCode.compareTo(checkedOther.venueCode);
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof Venue venue && Objects.equals(venueCode, venue.venueCode);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(venueCode);
    }

    @Override
    public int compareTo(Venue other) {
        return venueCode.compareTo(Objects.requireNonNull(other, "Other venue must not be null").venueCode);
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof Venue venue && venueCode.equals(venue.venueCode);
    }

    @Override
    public int hashCode() {
        return venueCode.hashCode();
    }
}
