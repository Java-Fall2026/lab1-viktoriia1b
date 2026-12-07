package ua.conference.model;

import ua.conference.util.ConferenceUtils;

import java.util.Objects;

public record Venue(String venueCode, String name, int capacity) implements Comparable<Venue> {
    public Venue {
        venueCode = ConferenceUtils.requireNotBlank(venueCode, "Venue code");
        name = ConferenceUtils.requireNotBlank(name, "Venue name");
        ConferenceUtils.requirePositive(capacity, "Capacity");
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
