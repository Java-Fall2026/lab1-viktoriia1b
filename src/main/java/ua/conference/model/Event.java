package ua.conference.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import ua.conference.util.ConferenceUtils;
import ua.conference.validation.ValidDateRange;

import java.time.LocalDate;
import java.util.Locale;
import java.util.Objects;

@ValidDateRange
public class Event implements Comparable<Event> {
    @NotBlank(message = "Код події не може бути порожнім")
    @Size(min = 3, max = 30, message = "Код події має містити від 3 до 30 символів")
    private final String eventCode;

    @NotBlank(message = "Назва події не може бути порожньою")
    @Size(min = 3, max = 150, message = "Назва події має містити від 3 до 150 символів")
    private String title;

    @NotNull(message = "Майданчик події є обов'язковим")
    @Valid
    private final Venue venue;

    @NotBlank(message = "Категорія події не може бути порожньою")
    @Pattern(regexp = "^(?i)(TECH|SCIENCE|BUSINESS|ART)$",
            message = "Категорія має бути TECH, SCIENCE, BUSINESS або ART")
    private String category;

    @NotNull(message = "Дата початку події є обов'язковою")
    private LocalDate startDate;

    @NotNull(message = "Дата завершення події є обов'язковою")
    private LocalDate endDate;

    @JsonCreator
    public Event(@JsonProperty("eventCode") String eventCode,
                 @JsonProperty("title") String title,
                 @JsonProperty("venue") Venue venue,
                 @JsonProperty("category") String category,
                 @JsonProperty("startDate") LocalDate startDate,
                 @JsonProperty("endDate") LocalDate endDate) {
        this.eventCode = trimIfPresent(eventCode);
        this.title = trimIfPresent(title);
        this.venue = venue;
        this.category = category == null ? null : category.trim().toUpperCase(Locale.ROOT);
        this.startDate = startDate;
        this.endDate = endDate;
    }

    private static String trimIfPresent(String value) {
        return value == null ? null : value.trim();
    }

    public String getEventCode() { return eventCode; }
    public String getTitle() { return title; }
    public Venue getVenue() { return venue; }
    public String getCategory() { return category; }
    public LocalDate getStartDate() { return startDate; }
    public LocalDate getEndDate() { return endDate; }

    public void setTitle(String title) { this.title = ConferenceUtils.requireNotBlank(title, "Title"); }
    public void setCategory(String category) {
        this.category = category == null ? null : category.trim().toUpperCase(Locale.ROOT);
    }

    public void setStartDate(LocalDate startDate) {
        LocalDate checkedStartDate = ConferenceUtils.requireNotNull(startDate, "Start date");
        validateDateRange(checkedStartDate, endDate);
        this.startDate = checkedStartDate;
    }

    public void setEndDate(LocalDate endDate) {
        LocalDate checkedEndDate = ConferenceUtils.requireNotNull(endDate, "End date");
        validateDateRange(startDate, checkedEndDate);
        this.endDate = checkedEndDate;
    }

    private static void validateDateRange(LocalDate startDate, LocalDate endDate) {
        if (startDate != null && endDate != null && endDate.isBefore(startDate)) {
            throw new IllegalArgumentException("End date must be on or after start date");
        }
    }

    @Override
    public int compareTo(Event other) {
        Event checkedOther = Objects.requireNonNull(other, "Other event must not be null");
        if (eventCode == null) {
            return checkedOther.eventCode == null ? 0 : -1;
        }
        return checkedOther.eventCode == null ? 1 : eventCode.compareTo(checkedOther.eventCode);
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof Event event && Objects.equals(eventCode, event.eventCode);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(eventCode);
    }
}
