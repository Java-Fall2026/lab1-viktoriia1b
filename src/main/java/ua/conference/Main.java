package ua.conference;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.conference.model.Category;
import ua.conference.model.Event;
import ua.conference.model.Venue;
import ua.conference.repository.EventRepository;
import ua.conference.repository.SortOrder;
import ua.conference.repository.VenueRepository;

import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.TreeSet;
import java.util.stream.Stream;

public class Main {
    private static final Logger LOGGER = LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) {
        System.setOut(new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8));

        VenueRepository venues = new VenueRepository();
        Venue venueA = new Venue("HALL-A", "Central Hall", 500);
        Venue venueB = new Venue("HALL-B", "Innovation Center", 250);
        Venue venueC = new Venue("HALL-C", "Central Studio", 120);
        Venue venueD = new Venue("HALL-D", "Science Forum", 500);
        venues.addAll(List.of(venueA, venueB, venueC, venueD));

        EventRepository events = new EventRepository();
        events.addAll(List.of(
                new Event("CONF-2026", "Java Conference", venueA, Category.TECH,
                        LocalDate.of(2026, 11, 10), LocalDate.of(2026, 11, 12)),
                new Event("SCI-2026", "Research Horizons", venueD, Category.SCIENCE,
                        LocalDate.of(2026, 10, 5), LocalDate.of(2026, 10, 7)),
                new Event("BIZ-2026", "Future of Business", venueB, Category.BUSINESS,
                        LocalDate.of(2026, 11, 10), LocalDate.of(2026, 11, 11)),
                new Event("TECH-2027", "Science and Technology Expo", venueC, Category.TECH,
                        LocalDate.of(2027, 2, 15), LocalDate.of(2027, 2, 16)),
                new Event("ART-2027", "Digital Arts Week", venueA, Category.ART,
                        LocalDate.of(2027, 4, 20), LocalDate.of(2027, 4, 22))));

        System.out.println("Природне сортування подій: "
                + events.findAllSorted(Comparator.naturalOrder()).stream().map(Event::getEventCode).toList());
        List<Event> naturalEvents = events.findAll();
        Collections.sort(naturalEvents);
        LOGGER.info("Sorted {} events by natural event code order", naturalEvents.size());
        System.out.println("Collections.sort для подій: "
                + naturalEvents.stream().map(Event::getEventCode).toList());
        List<Venue> naturalVenues = venues.findAll();
        Collections.sort(naturalVenues);
        LOGGER.info("Sorted {} venues by natural venue code order", naturalVenues.size());
        System.out.println("Природне сортування майданчиків: "
                + naturalVenues.stream().map(Venue::venueCode).toList());

        System.out.println("Події за датою початку: " + eventCodes(events.findAllSortedByStartDate()));
        System.out.println("Події за категорією та спаданням дати: "
                + eventCodes(events.findAllSortedByCategoryAndStartDateDesc()));
        System.out.println("Майданчики за спаданням місткості: "
                + venueCodes(venues.findAllSortedByCapacityDesc()));
        System.out.println("Майданчики за назвою та місткістю: "
                + venueCodes(venues.findAllSortedByNameAndCapacity()));
        System.out.println("Коди подій за зростанням: "
                + eventCodes(events.findAllSortedByIdentity(SortOrder.ASC)));
        System.out.println("Коди подій за спаданням: "
                + eventCodes(events.findAllSortedByIdentity(SortOrder.DESC)));

        TreeSet<Venue> venuesByCapacity = new TreeSet<>(Comparator.comparingInt(Venue::capacity));
        venuesByCapacity.add(new Venue("TEMP-A", "Temporary Hall A", 90));
        venuesByCapacity.add(new Venue("TEMP-B", "Temporary Hall B", 90));
        LOGGER.info("TreeSet retained {} venues with capacity-based comparison", venuesByCapacity.size());
        System.out.println("Розмір TreeSet для двох майданчиків однакової місткості: "
                + venuesByCapacity.size());

        System.out.println("Пошук подій за назвою: "
                + eventCodes(events.findByTitleContaining("SCIENCE")));
        System.out.println("Події у діапазоні дат: "
                + eventCodes(events.findByStartDateBetween(
                        LocalDate.of(2026, 11, 10), LocalDate.of(2027, 2, 15))));
        System.out.println("Технологічні події після дати: "
                + eventCodes(events.findByCategoryAndStartDateAfter("TECH", LocalDate.of(2026, 11, 10))));
        System.out.println("Унікальні категорії: " + events.findDistinctCategories());
        System.out.println("Пошук майданчиків за назвою: " + venueCodes(venues.findByNameContaining("CENTRAL")));
        System.out.println("Майданчики у діапазоні місткості: "
                + venueCodes(venues.findByCapacityBetween(120, 500)));
        System.out.println("Майданчики за назвою та мінімальною місткістю: "
                + venueCodes(venues.findByNameContainingAndMinCapacity("central", 200)));
        System.out.println("Найбільші майданчики: " + venueCodes(venues.findTopLargestVenues(2)));

        EventRepository emptyEvents = new EventRepository();
        System.out.println("Пошук за відсутньою категорією: "
                + emptyEvents.findFirstByCategory("ART").map(Event::getTitle).orElse("подію не знайдено"));
        System.out.println("Пошук за відсутнім порогом місткості: "
                + new VenueRepository().findFirstByMinCapacity(1000).map(Venue::name)
                        .orElseGet(() -> "майданчик не знайдено"));
        events.findFirstByCategory("SCIENCE").ifPresent(event ->
                System.out.println("Знайдено наукову подію: " + event.getTitle()));
        try {
            emptyEvents.findFirstByCategory("ART")
                    .orElseThrow(() -> new NoSuchElementException("No art event found"));
        } catch (NoSuchElementException exception) {
            LOGGER.error("Optional lookup failed as demonstrated", exception);
            System.out.println("Оброблено відсутній результат через orElseThrow.");
        }

        System.out.println("Групування подій за категоріями: "
                + events.groupByCategory().entrySet().stream()
                        .map(entry -> entry.getKey() + "=" + entry.getValue().size()).toList());
        System.out.println("Кількість подій за категоріями: " + events.countEventsByCategory());
        System.out.println("Середня місткість за першою літерою назви: " + venues.averageCapacityByNamePrefix());
        System.out.println("Загальна місткість: " + venues.getTotalCapacity());
        System.out.println("Загальна місткість порожнього репозиторію: " + new VenueRepository().getTotalCapacity());

        Stream<Event> eventStream = events.stream();
        System.out.println("Кількість подій у потоці: " + eventStream.count());
        try {
            eventStream.toList();
        } catch (IllegalStateException exception) {
            LOGGER.error("Attempted to reuse a consumed event stream", exception);
            System.out.println("Повторне використання спожитого потоку оброблено.");
        }
        LOGGER.info("Lab 05 demonstration completed");
        LOGGER.warn("This message demonstrates the WARN logging level");
    }

    private static List<String> eventCodes(List<Event> events) {
        return events.stream().map(Event::getEventCode).toList();
    }

    private static List<String> venueCodes(List<Venue> venues) {
        return venues.stream().map(Venue::venueCode).toList();
    }
}
