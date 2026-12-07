package ua.conference.storage;

import jakarta.validation.Validation;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ua.conference.config.AppConfig;
import ua.conference.loader.DataLoader;
import ua.conference.loader.LoadResult;
import ua.conference.model.Event;
import ua.conference.model.Venue;
import ua.conference.repository.EventRepository;
import ua.conference.repository.VenueRepository;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FileStorageAndValidationTest {
    private static final ValidatorFactory VALIDATOR_FACTORY = Validation.buildDefaultValidatorFactory();
    private static final Validator VALIDATOR = VALIDATOR_FACTORY.getValidator();

    @TempDir
    Path temporaryDirectory;

    @Test
    @DisplayName("JSON storage saves and loads an equal venue list")
    void jsonStorageRoundTripsVenueList() throws IOException {
        FileStorage<Venue> storage = new FileStorage<>(Venue.class);
        List<Venue> expected = List.of(new Venue("HALL-A", "Central Hall", 300));
        Path file = temporaryDirectory.resolve("venues.json");

        storage.save(file, expected);

        List<Venue> actual = storage.load(file);
        assertEquals(expected, actual);
        assertEquals(expected.get(0).name(), actual.get(0).name());
        assertEquals(expected.get(0).capacity(), actual.get(0).capacity());
    }

    @Test
    @DisplayName("YAML storage saves and loads an equal event list")
    void yamlStorageRoundTripsEventList() throws IOException {
        FileStorage<Event> storage = new FileStorage<>(Event.class);
        List<Event> expected = List.of(validEvent("EVT-2026-001", LocalDate.of(2026, 11, 2),
                LocalDate.of(2026, 11, 3)));
        Path file = temporaryDirectory.resolve("events.yaml");

        storage.save(file, expected);

        List<Event> actual = storage.load(file);
        assertEquals(expected, actual);
        assertEquals(expected.get(0).getStartDate(), actual.get(0).getStartDate());
        assertEquals(expected.get(0).getVenue(), actual.get(0).getVenue());
    }

    @Test
    @DisplayName("Serialized event dates use ISO strings")
    void serializesDatesAsIsoStrings() throws IOException {
        FileStorage<Event> storage = new FileStorage<>(Event.class);
        Path file = temporaryDirectory.resolve("events.json");
        storage.save(file, List.of(validEvent("EVT-2026-002", LocalDate.of(2026, 11, 2),
                LocalDate.of(2026, 11, 3))));

        String content = Files.readString(file);
        assertTrue(content.contains("\"2026-11-02\""));
        assertFalse(content.contains("[2026,11,2]"));
    }

    @Test
    @DisplayName("Unknown file extensions are rejected")
    void rejectsUnknownFileExtension() {
        FileStorage<Venue> storage = new FileStorage<>(Venue.class);

        assertThrows(IllegalArgumentException.class,
                () -> storage.load(temporaryDirectory.resolve("venues.csv")));
    }

    @Test
    @DisplayName("File format detection accepts case-insensitive JSON and YAML extensions")
    void detectsSupportedExtensionsCaseInsensitively() {
        assertEquals(DataFormat.JSON, DataFormat.fromPath(temporaryDirectory.resolve("venues.JSON")));
        assertEquals(DataFormat.YAML, DataFormat.fromPath(temporaryDirectory.resolve("events.YmL")));
    }

    @Test
    @DisplayName("Venue validation reports blank identity, name, and non-positive capacity")
    void validatesRequiredAndPositiveVenueFields() {
        Venue invalid = new Venue(" ", " ", 0);

        Set<String> fields = fieldsOf(VALIDATOR.validate(invalid));

        assertTrue(fields.containsAll(Set.of("venueCode", "name", "capacity")));
    }

    @Test
    @DisplayName("Venue validation reports an invalid code pattern")
    void validatesVenueCodePattern() {
        assertTrue(fieldsOf(VALIDATOR.validate(new Venue("hall-a", "Main Hall", 100)))
                .contains("venueCode"));
    }

    @Test
    @DisplayName("Venue validation reports name size violations")
    void validatesVenueNameSize() {
        assertTrue(fieldsOf(VALIDATOR.validate(new Venue("HALL-A", "X", 100))).contains("name"));
    }

    @Test
    @DisplayName("Venue validation reports capacity upper-bound violations")
    void validatesVenueCapacityMaximum() {
        assertTrue(fieldsOf(VALIDATOR.validate(new Venue("HALL-A", "Main Hall", 100001)))
                .contains("capacity"));
    }

    @Test
    @DisplayName("Event validation reports blank identity and title")
    void validatesRequiredEventText() {
        Event invalid = new Event("", "", new Venue("HALL-A", "Main Hall", 100),
                "TECH", LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 3));

        Set<String> fields = fieldsOf(VALIDATOR.validate(invalid));

        assertTrue(fields.containsAll(Set.of("eventCode", "title")));
    }

    @Test
    @DisplayName("Event validation reports identity and title size violations")
    void validatesEventTextSizes() {
        Event invalid = new Event("AB", "XY", new Venue("HALL-A", "Main Hall", 100),
                "TECH", LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 3));

        Set<String> fields = fieldsOf(VALIDATOR.validate(invalid));

        assertTrue(fields.containsAll(Set.of("eventCode", "title")));
    }

    @Test
    @DisplayName("Event validation reports missing venue and dates")
    void validatesRequiredEventReferencesAndDates() {
        Event invalid = new Event("EVT-2026-003", "Valid Event", null,
                "TECH", null, null);

        Set<String> fields = fieldsOf(VALIDATOR.validate(invalid));

        assertTrue(fields.containsAll(Set.of("venue", "startDate", "endDate")));
    }

    @Test
    @DisplayName("Event validation reports blank or unsupported categories")
    void validatesEventCategory() {
        Event invalid = new Event("EVT-2026-004", "Valid Event", new Venue("HALL-A", "Main Hall", 100),
                "MUSIC", LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 3));

        assertTrue(fieldsOf(VALIDATOR.validate(invalid)).contains("category"));
    }

    @Test
    @DisplayName("Valid event date ranges pass and reversed ranges fail validation")
    void validatesDateRangeConstraint() {
        Event valid = validEvent("EVT-2026-005", LocalDate.of(2026, 11, 2),
                LocalDate.of(2026, 11, 3));
        Event invalid = validEvent("EVT-2026-006", LocalDate.of(2026, 11, 3),
                LocalDate.of(2026, 11, 2));

        assertTrue(VALIDATOR.validate(valid).isEmpty());
        assertTrue(VALIDATOR.validate(invalid).stream()
                .anyMatch(violation -> violation.getPropertyPath().toString().equals("endDate")
                        && violation.getMessage().contains("Дата завершення")));
    }

    @Test
    @DisplayName("Data loader rejects invalid objects and records every validation violation")
    void dataLoaderRejectsInvalidObjectsAndAllViolations() throws IOException {
        FileStorage<Venue> storage = new FileStorage<>(Venue.class);
        VenueRepository repository = new VenueRepository();
        Path file = temporaryDirectory.resolve("invalid-venues.json");
        storage.save(file, List.of(
                new Venue("HALL-A", "Main Hall", 100),
                new Venue("", "X", 0)));

        LoadResult result = new DataLoader<>(storage, repository, VALIDATOR, "venueCode").load(file);

        assertEquals(2, result.readCount());
        assertEquals(1, result.addedCount());
        assertEquals(1, result.rejectedRecordCount());
        assertTrue(result.rejected().size() >= 4);
        assertEquals(1, repository.size());
    }

    @Test
    @DisplayName("Data loader reports duplicate identities without propagating the exception")
    void dataLoaderReportsDuplicateIdentities() throws IOException {
        FileStorage<Venue> storage = new FileStorage<>(Venue.class);
        VenueRepository repository = new VenueRepository();
        Path file = temporaryDirectory.resolve("duplicate-venues.json");
        storage.save(file, List.of(new Venue("HALL-A", "Main Hall", 100),
                new Venue("HALL-A", "Second Hall", 200)));

        LoadResult result = new DataLoader<>(storage, repository, VALIDATOR, "venueCode").load(file);

        assertEquals(1, result.addedCount());
        assertEquals(1, result.rejectedRecordCount());
        assertEquals("venueCode", result.rejected().get(0).field());
        assertEquals(1, repository.size());
    }

    @Test
    @DisplayName("Broken and missing files return file-level load rejections")
    void dataLoaderHandlesBrokenAndMissingFiles() throws IOException {
        DataLoader<Venue> loader = new DataLoader<>(
                new FileStorage<>(Venue.class), new VenueRepository(), VALIDATOR, "venueCode");
        Path brokenFile = temporaryDirectory.resolve("broken.json");
        Files.writeString(brokenFile, "[{\"venueCode\":\"HALL-A\"");

        LoadResult broken = loader.load(brokenFile);
        LoadResult missing = loader.load(temporaryDirectory.resolve("missing.json"));

        assertEquals(0, broken.readCount());
        assertEquals(1, broken.rejectedRecordCount());
        assertEquals(0, missing.readCount());
        assertEquals(1, missing.rejectedRecordCount());
    }

    @Test
    @DisplayName("Missing required configuration errors include the requested key")
    void missingConfigurationKeyIsNamedInException() throws IOException {
        AppConfig config = new AppConfig();
        String key = "test.missing.configuration.key";

        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> config.getRequiredProperty(key));

        assertTrue(exception.getMessage().contains(key));
    }

    private static Event validEvent(String eventCode, LocalDate startDate, LocalDate endDate) {
        return new Event(eventCode, "Valid Conference", new Venue("HALL-A", "Main Hall", 100),
                "TECH", startDate, endDate);
    }

    private static <T> Set<String> fieldsOf(Set<ConstraintViolation<T>> violations) {
        return violations.stream()
                .map(violation -> violation.getPropertyPath().toString())
                .collect(Collectors.toSet());
    }
}
