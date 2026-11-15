package ua.conference;

import ua.conference.loader.VenueLoader;
import ua.conference.model.Category;
import ua.conference.model.Event;
import ua.conference.model.EventRegistration;
import ua.conference.model.Participant;
import ua.conference.model.TicketType;
import ua.conference.model.Venue;
import ua.conference.repository.GenericRepository;
import ua.conference.util.ConferenceUtils;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

public class Main {
    public static void main(String[] args) {
        Participant participant = new Participant(" ALICE@EXAMPLE.COM ", "Alice Example", "Example Labs");
        Participant identicalParticipant = new Participant("alice@example.com", "Alice Example", "Example Labs");
        Venue venue = new Venue("HALL-A", "Main Hall", 300);
        Event event = new Event("JAVA-2026", "Java Conference", venue, Category.TECH,
                LocalDate.of(2026, 11, 10), LocalDate.of(2026, 11, 12));
        EventRegistration registration = new EventRegistration(event, participant, TicketType.STANDARD,
                LocalDate.of(2026, 11, 5));

        System.out.println("Participant email: " + participant.email());
        System.out.println("Available categories:");
        for (Category category : Category.values()) {
            System.out.println("  " + category);
        }
        String categoryDescription = switch (event.getCategory()) {
            case TECH -> "Technology conference";
            case SCIENCE -> "Scientific conference";
            case BUSINESS -> "Business conference";
            case ART -> "Arts event";
        };
        String ticketDescription = switch (registration.ticketType()) {
            case STANDARD -> "Standard ticket";
            case VIP -> "VIP ticket";
            case SPEAKER -> "Speaker ticket";
            case PRESS -> "Press pass";
        };
        System.out.println("Category description: " + categoryDescription);
        System.out.println("Ticket description: " + ticketDescription);
        System.out.println("VIP ticket price multiplier: " + TicketType.VIP.getPriceMultiplier());
        try {
            TicketType.valueOf("GOLD");
        } catch (IllegalArgumentException exception) {
            System.out.println("Unknown ticket type: GOLD");
        }

        try {
            new Participant("", "Invalid", "Example Labs");
        } catch (IllegalArgumentException exception) {
            System.out.println("Validation error: " + exception.getMessage());
        }

        System.out.println("Participants are equal: " + participant.equals(identicalParticipant));
        System.out.println("Participant hash codes match: " + (participant.hashCode() == identicalParticipant.hashCode()));
        System.out.println("Participant: " + participant);
        System.out.println("Event duration: " + ConferenceUtils.eventDays(event) + " days");
        System.out.println("Days until event starts: " + ConferenceUtils.daysBeforeEvent(registration));

        List<Venue> loadedVenues = VenueLoader.load(Path.of("data", "venues.csv"));
        System.out.println("Venues loaded successfully: " + loadedVenues.size());
        VenueLoader.load(Path.of("data", "missing-venues.csv"));

        try {
            event.setTitle(" ");
        } catch (IllegalArgumentException exception) {
            System.out.println("Event title validation error: " + exception.getMessage());
        }

        System.out.println("\nParticipant repository");
        GenericRepository<Participant> participantRepository = new GenericRepository<>(Participant::email);
        GenericRepository<Venue> venueRepository = new GenericRepository<>(Venue::venueCode);
        GenericRepository<Event> eventRepository = new GenericRepository<>(Event::getEventCode);
        GenericRepository<EventRegistration> registrationRepository = new GenericRepository<>(
                item -> item.event().getEventCode() + ":" + item.participant().email());

        Participant alice = new Participant("alice@example.com", "Alice Example", "Example Labs");
        Participant bob = new Participant("bob@example.com", "Bob Example", "Example Labs");
        Venue hallA = new Venue("HALL-A", "Main Hall", 300);
        Venue hallB = new Venue("HALL-B", "Side Hall", 200);
        Event javaEvent = new Event("CONF-2026", "Java Conference", hallA, Category.TECH,
                LocalDate.of(2026, 11, 10), LocalDate.of(2026, 11, 12));
        Event cloudEvent = new Event("CONF-2027", "Cloud Conference", hallB, Category.BUSINESS,
                LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 4));

        participantRepository.add(alice);
        participantRepository.add(bob);
        venueRepository.add(hallA);
        venueRepository.add(hallB);
        eventRepository.add(javaEvent);
        eventRepository.add(cloudEvent);

        EventRegistration aliceRegistration = new EventRegistration(javaEvent, alice, TicketType.STANDARD,
                LocalDate.of(2026, 11, 1));
        EventRegistration bobRegistration = new EventRegistration(cloudEvent, bob, TicketType.VIP,
                LocalDate.of(2026, 11, 25));
        registrationRepository.add(aliceRegistration);
        registrationRepository.add(bobRegistration);

        System.out.println("Participant found by email: " + participantRepository.findByIdentity("alice@example.com")
                .map(Participant::email).orElse("not found"));
        System.out.println("Search for missing email: " + participantRepository.findByIdentity("ghost@example.com")
                .map(Participant::email).orElse("not found"));

        System.out.println("Attempt to add a duplicate participant: " + participantRepository.add(new Participant("alice@example.com", "Alice Double", "Example Labs")));
        System.out.println("Participant repository size: " + participantRepository.size());

        System.out.println("Remove venue HALL-B: " + venueRepository.removeByIdentity("HALL-B"));
        System.out.println("Venues after removal: " + venueRepository.getAll());

        System.out.println("All registrations: " + registrationRepository.getAll());
        System.out.println("Event repository size: " + eventRepository.size());
    }
}
