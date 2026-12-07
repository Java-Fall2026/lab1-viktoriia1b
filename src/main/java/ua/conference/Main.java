package ua.conference;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.conference.config.AppConfig;
import ua.conference.loader.DataLoader;
import ua.conference.loader.LoadResult;
import ua.conference.loader.RejectedRecord;
import ua.conference.model.Event;
import ua.conference.model.Venue;
import ua.conference.repository.EventRepository;
import ua.conference.repository.VenueRepository;
import ua.conference.storage.FileStorage;

import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.TreeSet;
import java.util.stream.Stream;

public class Main {
    private static final Logger LOGGER = LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) {
        System.setOut(new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8));
        try (ValidatorFactory validatorFactory = Validation.buildDefaultValidatorFactory()) {
            run(new AppConfig(), validatorFactory.getValidator());
        } catch (IOException exception) {
            LOGGER.error("Unable to initialize the application configuration or save data", exception);
            System.out.println("Не вдалося завантажити налаштування або зберегти дані.");
        }
    }

    private static void run(AppConfig config, Validator validator) throws IOException {
        Path venuesInput = Path.of(config.getRequiredProperty("venues.input.path"));
        Path eventsInput = Path.of(config.getRequiredProperty("events.input.path"));
        Path brokenInput = Path.of(config.getRequiredProperty("broken.input.path"));
        Path venuesOutput = Path.of(config.getRequiredProperty("venues.output.path"));

        VenueRepository venues = new VenueRepository();
        LoadResult venueResult = new DataLoader<>(
                new FileStorage<>(Venue.class), venues, validator, "venueCode").load(venuesInput);
        printSummary("майданчиків", venueResult);
        printRejected(venueResult);

        EventRepository events = new EventRepository();
        LoadResult eventResult = new DataLoader<>(
                new FileStorage<>(Event.class), events, validator, "eventCode").load(eventsInput);
        printSummary("подій", eventResult);
        printRejected(eventResult);

        LoadResult brokenResult = new DataLoader<>(
                new FileStorage<>(Venue.class), new VenueRepository(), validator, "venueCode").load(brokenInput);
        System.out.println("Помилковий файл оброблено без зупинки програми.");
        printRejected(brokenResult);

        venues.add(new Venue("HALL-NEW", "Additional Conference Hall", 180));
        venues.removeByIdentity("HALL-L");
        FileStorage<Venue> venueStorage = new FileStorage<>(Venue.class);
        venueStorage.save(venuesOutput, venues.findAll());
        List<Venue> reloadedVenues = venueStorage.load(venuesOutput);
        System.out.println("Повторне читання збереженого файла збігається з репозиторієм: "
                + (reloadedVenues.equals(venues.findAll()) ? "так" : "ні"));
        System.out.println("Кількість завантажених подій: " + events.size());
    }

    private static void printSummary(String entityName, LoadResult result) {
        System.out.println("Завантаження " + entityName + ": прочитано " + result.readCount()
                + ", додано " + result.addedCount()
                + ", відхилено записів " + result.rejectedRecordCount() + ".");
    }

    private static void printRejected(LoadResult result) {
        result.rejected().stream()
                .map(Main::formatRejection)
                .forEach(System.out::println);
    }

    private static String formatRejection(RejectedRecord rejection) {
        String reason;
        if ("file".equals(rejection.field())) {
            reason = "Не вдалося прочитати або розібрати файл";
        } else if (rejection.message().contains("already registered")) {
            reason = "Ідентифікатор уже використано";
        } else {
            reason = rejection.message();
        }
        return "Відхилено запис №" + rejection.recordNumber() + ", поле "
                + rejection.field() + ": " + reason;
    }
}
