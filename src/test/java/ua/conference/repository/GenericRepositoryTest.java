package ua.conference.repository;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ua.conference.model.Category;
import ua.conference.model.Event;
import ua.conference.model.Participant;
import ua.conference.model.Venue;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GenericRepositoryTest {
    @Test
    @DisplayName("Adds and finds an entity by identity")
    void addsAndFindsEntityByIdentity() {
        GenericRepository<Participant> repository = new GenericRepository<>(Participant.class, Participant::email);
        Participant participant = new Participant("alice@example.com", "Alice Example", "Example Labs");

        repository.add(participant);

        assertEquals(Optional.of(participant), repository.findByIdentity("alice@example.com"));
    }

    @Test
    @DisplayName("Returns an empty Optional when an identity is missing")
    void returnsEmptyOptionalForMissingIdentity() {
        GenericRepository<Participant> repository = new GenericRepository<>(Participant.class, Participant::email);

        assertTrue(repository.findByIdentity("missing@example.com").isEmpty());
    }

    @Test
    @DisplayName("Throws DuplicateIdentityException when adding a duplicate")
    void throwsForDuplicateIdentity() {
        GenericRepository<Participant> repository = new GenericRepository<>(Participant.class, Participant::email);
        Participant participant = new Participant("alice@example.com", "Alice Example", "Example Labs");
        repository.add(participant);

        DuplicateIdentityException exception = assertThrows(DuplicateIdentityException.class,
                () -> repository.add(new Participant("alice@example.com", "Another Alice", "Example Labs")));

        assertTrue(exception.getMessage().contains("alice@example.com"));
        assertTrue(exception.getMessage().contains("Participant"));
        assertEquals(1, repository.size());
    }

    @Test
    @DisplayName("Returns false for an existing identity without changing the repository")
    void addIfAbsentRejectsDuplicate() {
        GenericRepository<Participant> repository = new GenericRepository<>(Participant.class, Participant::email);
        Participant participant = new Participant("alice@example.com", "Alice Example", "Example Labs");
        repository.add(participant);

        assertFalse(repository.addIfAbsent(participant));
        assertEquals(1, repository.size());
        assertEquals(participant, repository.findByIdentity("alice@example.com").orElseThrow());
    }

    @Test
    @DisplayName("Removes an existing identity and reports a missing identity")
    void removesExistingAndMissingIdentity() {
        GenericRepository<Venue> repository = new GenericRepository<>(Venue.class, Venue::venueCode);
        repository.add(new Venue("HALL-A", "Main Hall", 300));

        assertTrue(repository.removeByIdentity("HALL-A"));
        assertFalse(repository.removeByIdentity("HALL-A"));
        assertEquals(0, repository.size());
    }

    @Test
    @DisplayName("Returns an immutable snapshot from findAll")
    void findAllReturnsAnImmutableSnapshot() {
        GenericRepository<Participant> repository = new GenericRepository<>(Participant.class, Participant::email);
        Participant participant = new Participant("alice@example.com", "Alice Example", "Example Labs");
        repository.add(participant);
        List<Participant> snapshot = repository.findAll();

        assertThrows(UnsupportedOperationException.class,
                () -> snapshot.add(new Participant("bob@example.com", "Bob Example", "Example Labs")));
        assertEquals(1, repository.size());
        assertEquals(List.of(participant), repository.findAll());
    }

    @Test
    @DisplayName("Supports records and mutable domain classes")
    void supportsMultipleDomainTypes() {
        GenericRepository<Participant> participantRepository =
                new GenericRepository<>(Participant.class, Participant::email);
        GenericRepository<Venue> venueRepository = new GenericRepository<>(Venue.class, Venue::venueCode);
        GenericRepository<Event> eventRepository = new GenericRepository<>(Event.class, Event::getEventCode);
        Participant participant = new Participant("alice@example.com", "Alice Example", "Example Labs");
        Venue venue = new Venue("HALL-A", "Main Hall", 300);
        Event event = new Event("CONF-1", "Conference", venue, Category.TECH.name(),
                LocalDate.of(2026, 11, 10), LocalDate.of(2026, 11, 12));

        participantRepository.add(participant);
        venueRepository.add(venue);
        eventRepository.add(event);
        event.setTitle("Updated Conference");

        assertEquals(participant, participantRepository.findByIdentity("alice@example.com").orElseThrow());
        assertEquals(venue, venueRepository.findByIdentity("HALL-A").orElseThrow());
        assertEquals(event, eventRepository.findByIdentity("CONF-1").orElseThrow());
        assertEquals("Updated Conference", eventRepository.findByIdentity("CONF-1").orElseThrow().getTitle());
    }

    @Test
    @DisplayName("Adds a collection and ignores duplicate identities")
    void addsCollectionAndIgnoresDuplicates() {
        GenericRepository<Venue> repository = new GenericRepository<>(Venue.class, Venue::venueCode);

        repository.addAll(List.of(
                new Venue("HALL-A", "Main Hall", 300),
                new Venue("HALL-A", "Duplicate Hall", 100),
                new Venue("HALL-B", "Side Hall", 200)));

        assertEquals(2, repository.size());
        assertEquals("Main Hall", repository.findByIdentity("HALL-A").orElseThrow().name());
    }

    @Test
    @DisplayName("Rejects null items and blank identities")
    void rejectsNullItemsAndBlankIdentities() {
        GenericRepository<Participant> repository = new GenericRepository<>(Participant.class, Participant::email);
        GenericRepository<Participant> blankIdentityRepository =
                new GenericRepository<>(Participant.class, participant -> " ");
        Participant participant = new Participant("alice@example.com", "Alice Example", "Example Labs");

        assertThrows(IllegalArgumentException.class, () -> repository.add(null));
        assertThrows(IllegalArgumentException.class, () -> blankIdentityRepository.add(participant));
        assertEquals(0, repository.size());
        assertEquals(0, blankIdentityRepository.size());
    }
}
