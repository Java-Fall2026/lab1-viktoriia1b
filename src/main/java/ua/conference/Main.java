package ua.conference;

import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.conference.api.ApiServer;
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

public class Main {
    private static final Logger LOGGER = LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) throws Exception {
        System.setOut(new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8));
        AppConfig config = new AppConfig();
        int port = Integer.parseInt(config.getRequiredProperty("server.port"));
        Path venuesInput = Path.of(config.getRequiredProperty("venues.input.path"));
        Path eventsInput = Path.of(config.getRequiredProperty("events.input.path"));
        Path venuesExport = Path.of(config.getRequiredProperty("venues.export.path"));
        Path eventsExport = Path.of(config.getRequiredProperty("events.export.path"));

        VenueRepository venues = new VenueRepository();
        EventRepository events = new EventRepository();
        try (ValidatorFactory validatorFactory = Validation.buildDefaultValidatorFactory()) {
            var validator = validatorFactory.getValidator();
            LoadResult venueResult = new DataLoader<>(
                    new FileStorage<>(Venue.class), venues, validator, "venueCode").load(venuesInput);
            LoadResult eventResult = new DataLoader<>(
                    new FileStorage<>(Event.class), events, validator, "eventCode").load(eventsInput);
            printSummary("майданчиків", venueResult);
            printRejected(venueResult);
            printSummary("подій", eventResult);
            printRejected(eventResult);
        }

        ApiServer apiServer = new ApiServer(port, events, venues);
        apiServer.start();
        System.out.println("Сервер API запущено: http://localhost:" + apiServer.port());
        Runtime.getRuntime().addShutdownHook(new Thread(
                () -> persistAndStop(apiServer, venues, events, venuesExport, eventsExport),
                "api-shutdown-hook"));
    }

    private static void persistAndStop(ApiServer server, VenueRepository venues, EventRepository events,
                                       Path venuesExport, Path eventsExport) {
        try {
            server.stop();
            LOGGER.info("API server stopped gracefully");
        } catch (Exception exception) {
            LOGGER.error("Unable to stop API server gracefully", exception);
        }
        try {
            new FileStorage<>(Venue.class).save(venuesExport, venues.findAll());
            LOGGER.info("Persisted venue repository to {}", venuesExport);
        } catch (IOException exception) {
            LOGGER.error("Unable to persist venues to {}", venuesExport, exception);
        }
        try {
            new FileStorage<>(Event.class).save(eventsExport, events.findAll());
            LOGGER.info("Persisted event repository to {}", eventsExport);
        } catch (IOException exception) {
            LOGGER.error("Unable to persist events to {}", eventsExport, exception);
        }
    }

    private static void printSummary(String entityName, LoadResult result) {
        System.out.println("Завантаження " + entityName + ": прочитано " + result.readCount()
                + ", додано " + result.addedCount()
                + ", відхилено записів " + result.rejectedRecordCount() + ".");
    }

    private static void printRejected(LoadResult result) {
        result.rejected().stream().map(Main::formatRejection).forEach(System.out::println);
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
