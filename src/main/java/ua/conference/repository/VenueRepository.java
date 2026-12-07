package ua.conference.repository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.conference.model.Venue;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

public class VenueRepository extends GenericRepository<Venue> {
    private static final Logger LOGGER = LoggerFactory.getLogger(VenueRepository.class);

    public VenueRepository() {
        super(Venue.class, Venue::venueCode);
    }

    public List<Venue> findAllSortedByCapacityDesc() {
        List<Venue> result = findAllSorted(Comparator.comparingInt(Venue::capacity).reversed());
        logSort("capacity descending", result.size());
        return result;
    }

    public List<Venue> findAllSortedByNameAndCapacity() {
        List<Venue> result = findAllSorted(Comparator
                .comparing(Venue::name, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
                .thenComparingInt(Venue::capacity)
                .thenComparing(Venue::venueCode));
        logSort("name ascending and capacity ascending", result.size());
        return result;
    }

    public List<Venue> findByNameContaining(String keyword) {
        String normalizedKeyword = normalizeKeyword(keyword);
        List<Venue> result = stream()
                .filter(venue -> venue.name().toLowerCase(Locale.ROOT)
                        .contains(normalizedKeyword.toLowerCase(Locale.ROOT)))
                .toList();
        logSearch("name containing '" + keyword + "'", result.size());
        return result;
    }

    public List<Venue> findByCapacityBetween(int minCapacity, int maxCapacity) {
        requireCapacityRange(minCapacity, maxCapacity);
        List<Venue> result = stream()
                .filter(venue -> venue.capacity() >= minCapacity && venue.capacity() <= maxCapacity)
                .toList();
        logSearch("capacity between " + minCapacity + " and " + maxCapacity, result.size());
        return result;
    }

    public List<Venue> findByNameContainingAndMinCapacity(String keyword, int minCapacity) {
        String normalizedKeyword = normalizeKeyword(keyword).toLowerCase(Locale.ROOT);
        if (minCapacity < 0) {
            IllegalArgumentException exception = new IllegalArgumentException(
                    "Minimum capacity must not be negative");
            LOGGER.error("Invalid minimum venue capacity {}", minCapacity, exception);
            throw exception;
        }
        List<Venue> result = stream()
                .filter(venue -> venue.name().toLowerCase(Locale.ROOT).contains(normalizedKeyword)
                        && venue.capacity() >= minCapacity)
                .toList();
        logSearch("name containing '" + keyword + "' and minimum capacity " + minCapacity, result.size());
        return result;
    }

    public List<Venue> findTopLargestVenues(int limit) {
        if (limit < 0) {
            IllegalArgumentException exception = new IllegalArgumentException("Limit must not be negative");
            LOGGER.error("Invalid largest venues limit {}", limit, exception);
            throw exception;
        }
        List<Venue> result = stream()
                .sorted(Comparator.comparingInt(Venue::capacity).reversed()
                        .thenComparing(Venue::venueCode))
                .limit(limit)
                .toList();
        logSort("capacity descending for top venues", result.size());
        logSearch("top " + limit + " largest venues", result.size());
        return result;
    }

    public Optional<Venue> findFirstByMinCapacity(int minCapacity) {
        if (minCapacity < 0) {
            IllegalArgumentException exception = new IllegalArgumentException(
                    "Minimum capacity must not be negative");
            LOGGER.error("Invalid minimum venue capacity {}", minCapacity, exception);
            throw exception;
        }
        Optional<Venue> result = stream()
                .filter(venue -> venue.capacity() >= minCapacity)
                .findFirst();
        logSearch("first venue with minimum capacity " + minCapacity, result.map(venue -> 1).orElse(0));
        return result;
    }

    public Map<String, Double> averageCapacityByNamePrefix() {
        Map<String, Double> result = stream()
                .collect(Collectors.groupingBy(
                        venue -> venue.name().substring(0, 1).toUpperCase(Locale.ROOT),
                        Collectors.averagingInt(Venue::capacity)));
        LOGGER.info("Calculated average capacity for {} venue name prefixes", result.size());
        return result;
    }

    public int getTotalCapacity() {
        int total = stream()
                .map(Venue::capacity)
                .reduce(0, Integer::sum);
        LOGGER.info("Calculated total capacity for {} venues: {}", size(), total);
        return total;
    }

    private static String normalizeKeyword(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            IllegalArgumentException exception = new IllegalArgumentException(
                    "Search keyword must not be null or blank");
            LOGGER.error("Invalid venue search keyword", exception);
            throw exception;
        }
        return keyword.trim();
    }

    private static void requireCapacityRange(int minCapacity, int maxCapacity) {
        if (minCapacity < 0 || minCapacity > maxCapacity) {
            IllegalArgumentException exception = new IllegalArgumentException(
                    "Capacity range must have non-negative bounds and start on or before end");
            LOGGER.error("Invalid venue capacity range {} to {}", minCapacity, maxCapacity, exception);
            throw exception;
        }
    }

    private static void logSearch(String criterion, int count) {
        LOGGER.info("Venue search by {} returned {} matches", criterion, count);
        if (count == 0) {
            LOGGER.warn("Venue search by {} returned no matches", criterion);
        }
    }

    private static void logSort(String criterion, int count) {
        LOGGER.info("Sorted {} venues by {}", count, criterion);
    }
}
