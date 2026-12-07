package ua.conference.loader;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.conference.repository.DuplicateIdentityException;
import ua.conference.repository.GenericRepository;
import ua.conference.storage.FileStorage;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public final class DataLoader<T> {
    private static final Logger LOGGER = LoggerFactory.getLogger(DataLoader.class);

    private final FileStorage<T> storage;
    private final GenericRepository<T> repository;
    private final Validator validator;
    private final String identityField;

    public DataLoader(FileStorage<T> storage, GenericRepository<T> repository,
                      Validator validator, String identityField) {
        this.storage = Objects.requireNonNull(storage, "Storage must not be null");
        this.repository = Objects.requireNonNull(repository, "Repository must not be null");
        this.validator = Objects.requireNonNull(validator, "Validator must not be null");
        this.identityField = Objects.requireNonNull(identityField, "Identity field must not be null");
    }

    public LoadResult load(Path file) {
        final List<T> items;
        try {
            items = storage.load(file);
        } catch (IOException | SecurityException exception) {
            LOGGER.error("Unable to load data file {}", file, exception);
            List<RejectedRecord> fileFailure = List.of(
                    new RejectedRecord(0, "file", exception.getMessage()));
            logSummary(file, 0, 0, fileFailure);
            return new LoadResult(0, 0, fileFailure);
        }

        List<RejectedRecord> rejected = new ArrayList<>();
        int addedCount = 0;
        for (int index = 0; index < items.size(); index++) {
            T item = items.get(index);
            int recordNumber = index + 1;
            if (item == null) {
                logAndAdd(rejected, new RejectedRecord(recordNumber, "record", "Record must not be null"));
                continue;
            }
            Set<ConstraintViolation<T>> violations = validator.validate(item);
            if (!violations.isEmpty()) {
                violations.stream()
                        .sorted(Comparator.comparing(violation -> violation.getPropertyPath().toString()))
                        .map(violation -> new RejectedRecord(recordNumber,
                                violation.getPropertyPath().toString(), violation.getMessage()))
                        .forEach(rejection -> logAndAdd(rejected, rejection));
                continue;
            }

            try {
                repository.add(item);
                addedCount++;
            } catch (DuplicateIdentityException exception) {
                logAndAdd(rejected, new RejectedRecord(recordNumber, identityField, exception.getMessage()));
            }
        }
        logSummary(file, items.size(), addedCount, rejected);
        return new LoadResult(items.size(), addedCount, rejected);
    }

    private static void logAndAdd(List<RejectedRecord> rejected, RejectedRecord record) {
        rejected.add(record);
        LOGGER.warn("Rejected record {} field {}: {}", record.recordNumber(), record.field(), record.message());
    }

    private static void logSummary(Path file, int readCount, int addedCount, List<RejectedRecord> rejected) {
        int rejectedRecordCount = rejected.stream()
                .map(RejectedRecord::recordNumber)
                .distinct()
                .toList()
                .size();
        LOGGER.info("File {}: read {}, added {}, rejected {} records",
                file, readCount, addedCount, rejectedRecordCount);
    }
}
