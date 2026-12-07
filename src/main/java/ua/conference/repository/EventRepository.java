package ua.conference.repository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.conference.model.Category;
import ua.conference.model.Event;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

public class EventRepository extends GenericRepository<Event> {
    private static final Logger LOGGER = LoggerFactory.getLogger(EventRepository.class);

    public EventRepository() {
        super(Event.class, Event::getEventCode);
    }

    public List<Event> findAllSortedByStartDate() {
        List<Event> result = findAllSorted(
                Comparator.comparing(Event::getStartDate).thenComparing(Event::getEventCode));
        logSort("start date ascending, then event code ascending", result.size());
        return result;
    }

    public List<Event> findAllSortedByCategoryAndStartDateDesc() {
        Comparator<Event> comparator = Comparator
                .comparing(Event::getCategory, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(Event::getStartDate, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(Event::getEventCode)
                .reversed();
        List<Event> result = findAllSorted(comparator);
        logSort("category and start date descending", result.size());
        return result;
    }

    public List<Event> findByTitleContaining(String keyword) {
        String normalizedKeyword = normalizeKeyword(keyword, "title");
        List<Event> result = stream()
                .filter(event -> event.getTitle().toLowerCase(Locale.ROOT)
                        .contains(normalizedKeyword.toLowerCase(Locale.ROOT)))
                .toList();
        logSearch("title containing '" + keyword + "'", result.size());
        return result;
    }

    public List<Event> findByCategory(String category) {
        String checkedCategory = parseCategory(category);
        List<Event> result = stream()
                .filter(event -> checkedCategory.equals(event.getCategory()))
                .toList();
        logSearch("category " + checkedCategory, result.size());
        return result;
    }

    public List<Event> findByStartDateBetween(LocalDate from, LocalDate to) {
        requireDateRange(from, to);
        List<Event> result = stream()
                .filter(event -> !event.getStartDate().isBefore(from) && !event.getStartDate().isAfter(to))
                .toList();
        logSearch("start date between " + from + " and " + to, result.size());
        return result;
    }

    public List<Event> findByCategoryAndStartDateAfter(String category, LocalDate date) {
        String checkedCategory = parseCategory(category);
        if (date == null) {
            IllegalArgumentException exception = new IllegalArgumentException("Date must not be null");
            LOGGER.error("Invalid event start date search", exception);
            throw exception;
        }
        List<Event> result = stream()
                .filter(event -> event.getCategory().equals(checkedCategory)
                        && event.getStartDate().isAfter(date))
                .toList();
        logSearch("category " + checkedCategory + " and start date after " + date, result.size());
        return result;
    }

    public List<String> findDistinctCategories() {
        List<String> result = stream()
                .map(Event::getCategory)
                .distinct()
                .sorted()
                .toList();
        logSort("distinct categories ascending", result.size());
        logSearch("distinct categories", result.size());
        return result;
    }

    public Optional<Event> findFirstByCategory(String category) {
        String checkedCategory = parseCategory(category);
        Optional<Event> result = stream()
                .filter(event -> event.getCategory().equals(checkedCategory))
                .findFirst();
        logSearch("first event by category " + checkedCategory, result.map(event -> 1).orElse(0));
        return result;
    }

    public Map<String, List<Event>> groupByCategory() {
        Map<String, List<Event>> result = stream()
                .collect(Collectors.groupingBy(Event::getCategory));
        LOGGER.info("Grouped {} events into {} categories", size(), result.size());
        return result;
    }

    public Map<String, Long> countEventsByCategory() {
        Map<String, Long> result = stream()
                .collect(Collectors.groupingBy(Event::getCategory, Collectors.counting()));
        LOGGER.info("Counted {} events across {} categories", size(), result.size());
        return result;
    }

    private static String normalizeKeyword(String keyword, String fieldName) {
        if (keyword == null || keyword.isBlank()) {
            IllegalArgumentException exception = new IllegalArgumentException(
                    "Search keyword for " + fieldName + " must not be null or blank");
            LOGGER.error("Invalid event search keyword for {}", fieldName, exception);
            throw exception;
        }
        return keyword.trim();
    }

    private static void requireDateRange(LocalDate from, LocalDate to) {
        if (from == null || to == null || from.isAfter(to)) {
            IllegalArgumentException exception = new IllegalArgumentException(
                    "Date range must have non-null bounds and start on or before end");
            LOGGER.error("Invalid event start date range", exception);
            throw exception;
        }
    }

    private static String parseCategory(String category) {
        if (category == null || category.isBlank()) {
            IllegalArgumentException exception = new IllegalArgumentException(
                    "Category must not be null or blank");
            LOGGER.error("Invalid event category search", exception);
            throw exception;
        }
        try {
            return Category.valueOf(category.trim().toUpperCase(Locale.ROOT)).name();
        } catch (IllegalArgumentException exception) {
            LOGGER.error("Invalid event category {}", category, exception);
            throw exception;
        }
    }

    private static void logSearch(String criterion, int count) {
        LOGGER.info("Event search by {} returned {} matches", criterion, count);
        if (count == 0) {
            LOGGER.warn("Event search by {} returned no matches", criterion);
        }
    }

    private static void logSort(String criterion, int count) {
        LOGGER.info("Sorted {} events by {}", count, criterion);
    }
}
