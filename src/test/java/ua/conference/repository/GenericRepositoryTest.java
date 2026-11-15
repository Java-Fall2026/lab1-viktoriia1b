package ua.conference.repository;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ua.conference.model.Category;
import ua.conference.model.Event;
import ua.conference.model.EventRegistration;
import ua.conference.model.Participant;
import ua.conference.model.TicketType;
import ua.conference.model.Venue;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GenericRepositoryTest {
    @Test
    @DisplayName("Adds and finds a participant by normalized email")
    void addsAndFindsParticipantByEmail() {
        GenericRepository<Participant> repository = new GenericRepository<>(Participant::email);
        Participant participant = new Participant(" ALICE@EXAMPLE.COM ", "Alice Example", "Example Labs");

        assertTrue(repository.add(participant));
        assertEquals(1, repository.size());

        Optional<Participant> found = repository.findByIdentity("alice@example.com");
        assertTrue(found.isPresent());
        assertEquals("alice@example.com", found.get().email());
    }

    @Test
    @DisplayName("Adds and finds multiple domain entities by identity")
    void addsAndFindsMultipleEntityTypes() {
        Venue venue = new Venue("HALL-A", "Main Hall", 300);
        Event event = new Event("CONF-2026", "Java Conference", venue, Category.TECH,
                LocalDate.of(2026, 11, 10), LocalDate.of(2026, 11, 12));
        Participant participant = new Participant("bob@example.com", "Bob Example", "Example Labs");
        EventRegistration registration = new EventRegistration(event, participant, TicketType.VIP,
                LocalDate.of(2026, 11, 8));

        GenericRepository<Venue> venueRepository = new GenericRepository<>(Venue::venueCode);
        GenericRepository<Event> eventRepository = new GenericRepository<>(Event::getEventCode);
        GenericRepository<Participant> participantRepository = new GenericRepository<>(Participant::email);
        GenericRepository<EventRegistration> registrationRepository = new GenericRepository<>(
                item -> item.event().getEventCode() + ":" + item.participant().email());

        assertTrue(venueRepository.add(venue));
        assertTrue(eventRepository.add(event));
        assertTrue(participantRepository.add(participant));
        assertTrue(registrationRepository.add(registration));

        assertEquals("HALL-A", venueRepository.findByIdentity("HALL-A").orElseThrow().venueCode());
        assertEquals("CONF-2026", eventRepository.findByIdentity("CONF-2026").orElseThrow().getEventCode());
        assertEquals("bob@example.com", participantRepository.findByIdentity("bob@example.com").orElseThrow().email());

        EventRegistration foundRegistration = registrationRepository.findByIdentity("CONF-2026:bob@example.com").orElseThrow();
        assertEquals("CONF-2026", foundRegistration.event().getEventCode());
        assertEquals("bob@example.com", foundRegistration.participant().email());
    }

    @Test
    @DisplayName("Returns an empty Optional for missing identities")
    void returnsEmptyOptionalForMissingIdentity() {
        GenericRepository<Participant> repository = new GenericRepository<>(Participant::email);
        assertTrue(repository.findByIdentity("missing@example.com").isEmpty());
        assertFalse(repository.containsIdentity("missing@example.com"));
    }

    @Test
    @DisplayName("Rejects duplicate identities and preserves repository size")
    void rejectsDuplicateIdentities() {
        GenericRepository<Participant> repository = new GenericRepository<>(Participant::email);
        Participant first = new Participant("alice@example.com", "Alice Example", "Example Labs");
        Participant second = new Participant("alice@example.com", "Alice Duplicate", "Example Labs");

        assertTrue(repository.add(first));
        assertFalse(repository.add(second));
        assertEquals(1, repository.size());
        assertEquals(1, repository.getAll().size());
    }

    @Test
    @DisplayName("Removes items by object or identity and returns an immutable snapshot")
    void removesItemsAndReturnsImmutableSnapshot() {
        GenericRepository<Venue> repository = new GenericRepository<>(Venue::venueCode);
        Venue hallA = new Venue("HALL-A", "Main Hall", 300);
        Venue hallB = new Venue("HALL-B", "Side Hall", 200);

        repository.add(hallA);
        repository.add(hallB);

        assertTrue(repository.remove(hallA));
        assertEquals(1, repository.size());
        assertTrue(repository.removeByIdentity("HALL-B"));
        assertTrue(repository.getAll().isEmpty());

        List<Venue> snapshot = repository.getAll();
        assertNotNull(snapshot);
        assertEquals(List.of(), snapshot);
    }
}
