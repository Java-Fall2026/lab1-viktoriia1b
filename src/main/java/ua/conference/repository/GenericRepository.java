package ua.conference.repository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public class GenericRepository<T> {
    private static final Logger LOGGER = LoggerFactory.getLogger(GenericRepository.class);

    private final IdentityExtractor<T> identityExtractor;
    private final Map<String, T> storage = new LinkedHashMap<>();

    public GenericRepository(IdentityExtractor<T> identityExtractor) {
        this.identityExtractor = Objects.requireNonNull(identityExtractor, "Identity extractor must not be null");
    }

    public boolean add(T item) {
        if (item == null) {
            LOGGER.warn("Attempted to add a null entity to the repository");
            return false;
        }

        String identity = resolveIdentity(item);
        if (identity == null || identity.isBlank()) {
            LOGGER.warn("Attempted to add an entity with an invalid identity: {}", item);
            return false;
        }

        if (storage.containsKey(identity)) {
            LOGGER.warn("Duplicate entity identity detected during add: {}", identity);
            return false;
        }

        storage.put(identity, item);
        LOGGER.info("Added entity with identity {}", identity);
        return true;
    }

    public boolean remove(T item) {
        if (item == null) {
            LOGGER.warn("Attempted to remove a null entity from the repository");
            return false;
        }

        String identity = resolveIdentity(item);
        return removeByIdentity(identity);
    }

    public boolean removeByIdentity(String identity) {
        if (identity == null || identity.isBlank()) {
            LOGGER.warn("Attempted to remove an entity with a blank identity");
            return false;
        }

        T removed = storage.remove(identity);
        if (removed == null) {
            LOGGER.debug("No entity found for identity {} during removal", identity);
            return false;
        }

        LOGGER.info("Removed entity with identity {}", identity);
        return true;
    }

    public List<T> getAll() {
        return List.copyOf(new ArrayList<>(storage.values()));
    }

    public Optional<T> findByIdentity(String identity) {
        if (identity == null || identity.isBlank()) {
            LOGGER.debug("Repository lookup requested with blank identity");
            return Optional.empty();
        }

        T value = storage.get(identity);
        if (value == null) {
            LOGGER.debug("Repository lookup missed identity {}", identity);
            return Optional.empty();
        }

        LOGGER.debug("Repository lookup found identity {}", identity);
        return Optional.of(value);
    }

    public int size() {
        return storage.size();
    }

    public boolean containsIdentity(String identity) {
        return identity != null && !identity.isBlank() && storage.containsKey(identity);
    }

    private String resolveIdentity(T item) {
        String identity = identityExtractor.extract(item);
        if (identity == null) {
            return null;
        }
        return identity.trim();
    }
}
