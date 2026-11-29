package ua.conference;

import ua.conference.loader.VenueLoader;
import ua.conference.model.Category;
import ua.conference.model.Event;
import ua.conference.model.Participant;
import ua.conference.model.TicketType;
import ua.conference.model.Venue;
import ua.conference.repository.DuplicateIdentityException;
import ua.conference.repository.GenericRepository;
import ua.conference.util.ConferenceUtils;

import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

public class Main {
    public static void main(String[] args) {
        System.setOut(new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8));

        Participant participant = new Participant(" ALICE@EXAMPLE.COM ", "Alice Example", "Example Labs");
        Participant identicalParticipant = new Participant("alice@example.com", "Alice Example", "Example Labs");
        Venue demoVenue = new Venue("DEMO-HALL", "Demonstration Hall", 300);
        Event demoEvent = new Event("JAVA-2026", "Java Conference", demoVenue, Category.TECH,
                LocalDate.of(2026, 11, 10), LocalDate.of(2026, 11, 12));

        System.out.println("Електронна пошта учасника: " + participant.email());
        System.out.println("Опис категорії: " + ConferenceUtils.categoryDescription(demoEvent.getCategory()));
        System.out.println("Тип квитка: " + ConferenceUtils.ticketMessage(TicketType.STANDARD));
        System.out.println("Тривалість події: " + ConferenceUtils.eventDays(demoEvent) + " днів");
        System.out.println("Рівні записи: " + participant.equals(identicalParticipant));

        GenericRepository<Participant> participantRepository =
                new GenericRepository<>(Participant.class, Participant::email);
        GenericRepository<Venue> venueRepository =
                new GenericRepository<>(Venue.class, Venue::venueCode);
        GenericRepository<Event> eventRepository =
                new GenericRepository<>(Event.class, Event::getEventCode);

        participantRepository.add(participant);
        participantRepository.add(new Participant("bob@example.com", "Bob Example", "Example Labs"));

        List<Venue> loadedVenues = VenueLoader.load(Path.of("data", "venues.csv"));
        System.out.println("Завантажено майданчиків із CSV: " + loadedVenues.size());
        venueRepository.addAll(loadedVenues);

        Venue hallA = venueRepository.findByIdentity("HALL-A").orElseThrow();
        Event event = new Event("CONF-2026", "Java Conference", hallA, Category.TECH,
                LocalDate.of(2026, 11, 10), LocalDate.of(2026, 11, 12));
        eventRepository.add(event);
        event.setTitle("Updated Java Conference");

        System.out.println("Знайдено учасника: " + participantRepository.findByIdentity("alice@example.com")
                .map(Participant::email).orElse("не знайдено"));
        System.out.println("Відсутній учасник: " + participantRepository.findByIdentity("missing@example.com")
                .map(Participant::email).orElse("не знайдено"));
        System.out.println("Подія після зміни назви: "
                + eventRepository.findByIdentity("CONF-2026").orElseThrow().getTitle());

        try {
            participantRepository.add(new Participant("alice@example.com", "Duplicate Alice", "Example Labs"));
        } catch (DuplicateIdentityException exception) {
            System.out.println("Додавання дубліката через add відхилено.");
        }
        System.out.println("Додавання дубліката через addIfAbsent: "
                + participantRepository.addIfAbsent(participant));

        System.out.println("Видалення наявного майданчика HALL-C: "
                + venueRepository.removeByIdentity("HALL-C"));
        System.out.println("Видалення відсутнього майданчика: "
                + venueRepository.removeByIdentity("HALL-MISSING"));

        try {
            participantRepository.add(null);
        } catch (IllegalArgumentException exception) {
            System.out.println("Некоректний елемент відхилено.");
        }

        System.out.println("Кількість учасників: " + participantRepository.size());
        System.out.println("Кількість майданчиків: " + venueRepository.size());
        System.out.println("Кількість подій: " + eventRepository.size());
    }
}
