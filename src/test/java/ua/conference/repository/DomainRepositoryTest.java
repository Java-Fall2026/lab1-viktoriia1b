package ua.conference.repository;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ua.conference.model.Category;
import ua.conference.model.Event;
import ua.conference.model.Venue;

import java.time.LocalDate;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DomainRepositoryTest {
    private static final LocalDate DATE = LocalDate.of(2026, 11, 10);

    @Test
    @DisplayName("Natural ordering sorts events and venues by identity")
    void naturalOrderingSortsEventsAndVenuesByIdentity() {
        List<Event> eventList = List.of(event("Z-2", Category.TECH, DATE), event("A-1", Category.ART, DATE));
        List<Venue> venueList = List.of(venue("Z-HALL", "West", 20), venue("A-HALL", "East", 10));

        List<Event> sortedEvents = new java.util.ArrayList<>(eventList);
        List<Venue> sortedVenues = new java.util.ArrayList<>(venueList);
        Collections.sort(sortedEvents);
        Collections.sort(sortedVenues);

        assertEquals(List.of("A-1", "Z-2"), sortedEvents.stream().map(Event::getEventCode).toList());
        assertEquals(List.of("A-HALL", "Z-HALL"), sortedVenues.stream().map(Venue::venueCode).toList());
        assertTrue(event("A-1", Category.TECH, DATE).compareTo(event("A-1", Category.ART, DATE)) == 0);
        assertEquals(event("A-1", Category.TECH, DATE), event("A-1", Category.ART, DATE));
    }

    @Test
    @DisplayName("Date sorting uses the event code as a secondary key")
    void eventDateSortUsesCodeAsSecondaryKey() {
        EventRepository repository = new EventRepository();
        repository.addAll(List.of(event("EVT-B", Category.TECH, DATE), event("EVT-A", Category.TECH, DATE)));

        assertEquals(List.of("EVT-A", "EVT-B"),
                repository.findAllSortedByStartDate().stream().map(Event::getEventCode).toList());
    }

    @Test
    @DisplayName("Name sorting uses capacity as a secondary key")
    void venueNameSortUsesCapacityAsSecondaryKey() {
        VenueRepository repository = new VenueRepository();
        repository.addAll(List.of(venue("V-2", "Shared", 2), venue("V-1", "Shared", 1)));

        assertEquals(List.of("V-1", "V-2"),
                repository.findAllSortedByNameAndCapacity().stream().map(Venue::venueCode).toList());
    }

    @Test
    @DisplayName("Identity sorting in ascending and descending order returns reversals")
    void identityOrdersAreReversals() {
        VenueRepository repository = new VenueRepository();
        repository.addAll(List.of(venue("V-C", "C", 3), venue("V-A", "A", 1), venue("V-B", "B", 2)));

        List<Venue> ascending = repository.findAllSortedByIdentity(SortOrder.ASC);
        List<Venue> descending = repository.findAllSortedByIdentity(SortOrder.DESC);

        assertEquals(ascending.reversed(), descending);
    }

    @Test
    @DisplayName("Capacity comparisons remain accurate for close and large values")
    void capacitySortingHandlesCloseAndLargeValues() {
        VenueRepository repository = new VenueRepository();
        repository.addAll(List.of(
                venue("MAX", "Maximum", Integer.MAX_VALUE),
                venue("NEXT", "Next", Integer.MAX_VALUE - 1),
                venue("SMALL", "Small", 1)));

        assertEquals(List.of("MAX", "NEXT", "SMALL"),
                repository.findAllSortedByCapacityDesc().stream().map(Venue::venueCode).toList());
    }

    @Test
    @DisplayName("TreeSet may collapse distinct venues with equal comparator keys")
    void treeSetUsesComparatorEqualityInsteadOfVenueEquality() {
        Venue first = venue("T-A", "First", 100);
        Venue second = venue("T-B", "Second", 100);
        TreeSet<Venue> venues = new TreeSet<>(Comparator.comparingInt(Venue::capacity));

        venues.add(first);
        venues.add(second);

        assertFalse(first.equals(second));
        assertEquals(1, venues.size());
    }

    @Test
    @DisplayName("Text searches match case-insensitively and partially")
    void textSearchesMatchCaseInsensitively() {
        EventRepository events = new EventRepository();
        VenueRepository venues = new VenueRepository();
        Venue hall = venue("HALL-A", "Central Hall", 300);
        events.add(event("E-1", Category.TECH, DATE, "Java Conference", hall));
        venues.add(hall);

        assertEquals(List.of("E-1"),
                events.findByTitleContaining("JAVA").stream().map(Event::getEventCode).toList());
        assertEquals(List.of("HALL-A"),
                venues.findByNameContaining("CENTRAL").stream().map(Venue::venueCode).toList());
    }

    @Test
    @DisplayName("Inclusive range searches reject values outside their bounds")
    void rangeSearchesRejectOutOfRangeValues() {
        EventRepository events = new EventRepository();
        VenueRepository venues = new VenueRepository();
        events.addAll(List.of(event("BEFORE", Category.TECH, DATE.minusDays(1)),
                event("LOWER", Category.TECH, DATE), event("UPPER", Category.TECH, DATE.plusDays(2)),
                event("AFTER", Category.TECH, DATE.plusDays(3))));
        venues.addAll(List.of(venue("LOW", "Low", 99), venue("MIN", "Min", 100),
                venue("MAX", "Max", 200), venue("HIGH", "High", 201)));

        assertEquals(Set.of("LOWER", "UPPER"),
                Set.copyOf(events.findByStartDateBetween(DATE, DATE.plusDays(2)).stream()
                        .map(Event::getEventCode).toList()));
        assertEquals(Set.of("MIN", "MAX"),
                Set.copyOf(venues.findByCapacityBetween(100, 200).stream()
                        .map(Venue::venueCode).toList()));
    }

    @Test
    @DisplayName("Two-condition searches require both conditions to match")
    void twoConditionSearchesRequireBothMatches() {
        VenueRepository repository = new VenueRepository();
        repository.addAll(List.of(
                venue("A", "Central Small", 50),
                venue("B", "Central Large", 150),
                venue("C", "Remote Large", 200)));

        assertEquals(List.of("B"), repository.findByNameContainingAndMinCapacity("central", 100)
                .stream().map(Venue::venueCode).toList());
    }

    @Test
    @DisplayName("Single-object searches return empty optionals for missing matches")
    void missingSingleObjectSearchesAreEmpty() {
        EventRepository events = new EventRepository();
        VenueRepository venues = new VenueRepository();

        assertTrue(events.findFirstByCategory("ART").isEmpty());
        assertTrue(venues.findFirstByMinCapacity(100).isEmpty());
    }

    @Test
    @DisplayName("Grouping returns a category map with expected group sizes")
    void groupingReturnsExpectedCategoriesAndSizes() {
        EventRepository repository = new EventRepository();
        repository.addAll(List.of(event("T-1", Category.TECH, DATE),
                event("T-2", Category.TECH, DATE.plusDays(1)),
                event("A-1", Category.ART, DATE)));

        assertEquals(2, repository.groupByCategory().size());
        assertEquals(2, repository.groupByCategory().get("TECH").size());
        assertEquals(2L, repository.countEventsByCategory().get("TECH"));
    }

    @Test
    @DisplayName("Capacity aggregations safely handle empty and fractional averages")
    void capacityAggregationsHandleEmptyAndAveragePrecisely() {
        VenueRepository emptyRepository = new VenueRepository();
        VenueRepository repository = new VenueRepository();
        repository.addAll(List.of(venue("A-1", "Alpha One", 1), venue("A-2", "Alpha Two", 2)));

        assertEquals(0, emptyRepository.getTotalCapacity());
        assertEquals(3, repository.getTotalCapacity());
        assertEquals(1.5, repository.averageCapacityByNamePrefix().get("A"));
    }

    @Test
    @DisplayName("A consumed repository stream cannot be reused")
    void consumedRepositoryStreamCannotBeReused() {
        EventRepository repository = new EventRepository();
        repository.add(event("E-1", Category.TECH, DATE));
        Stream<Event> stream = repository.stream();

        assertEquals(1, stream.count());
        assertThrows(IllegalStateException.class, stream::toList);
    }

    @Test
    @DisplayName("Top venue search returns only the requested largest results")
    void topLargestVenuesRespectsLimit() {
        VenueRepository repository = new VenueRepository();
        repository.addAll(List.of(venue("V-1", "One", 10), venue("V-3", "Three", 30),
                venue("V-2", "Two", 20)));

        assertEquals(List.of("V-3", "V-2"),
                repository.findTopLargestVenues(2).stream().map(Venue::venueCode).toList());
    }

    private static Event event(String code, Category category, LocalDate startDate) {
        return event(code, category, startDate, code, venue("EVENT-HALL", "Event Hall", 100));
    }

    private static Event event(String code, Category category, LocalDate startDate, String title, Venue venue) {
        return new Event(code, title, venue, category.name(), startDate, startDate.plusDays(1));
    }

    private static Venue venue(String code, String name, int capacity) {
        return new Venue(code, name, capacity);
    }
}
