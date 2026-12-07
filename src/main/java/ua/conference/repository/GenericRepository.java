package ua.conference.repository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Comparator;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.stream.Stream;

public class GenericRepository<T> {
    private static final Logger LOGGER = LoggerFactory.getLogger(GenericRepository.class);

    private final Class<T> type;
    private final IdentityExtractor<T> extractor;
    private final ConcurrentMap<String, T> entities = new ConcurrentHashMap<>();

    public GenericRepository(Class<T> type, IdentityExtractor<T> extractor) {
        this.type = Objects.requireNonNull(type, "Type must not be null");
        this.extractor = Objects.requireNonNull(extractor, "Identity extractor must not be null");
    }

    public void add(T item) {
        String identity = identityOf(item);
        if (entities.putIfAbsent(identity, item) != null) {
            DuplicateIdentityException exception = new DuplicateIdentityException(identity, type);
            LOGGER.warn("Rejected duplicate {} identity {}", type.getSimpleName(), identity);
            throw exception;
        }

        LOGGER.info("Added {} with identity {}", type.getSimpleName(), identity);
    }

    public boolean addIfAbsent(T item) {
        String identity = identityOf(item);
        if (entities.putIfAbsent(identity, item) != null) {
            LOGGER.warn("Rejected duplicate {} identity {}", type.getSimpleName(), identity);
            return false;
        }

        LOGGER.info("Added {} with identity {}", type.getSimpleName(), identity);
        return true;
    }

    public boolean replace(T item) {
        String identity = identityOf(item);
        boolean replaced = entities.replace(identity, item) != null;
        if (replaced) {
            LOGGER.info("Replaced {} with identity {}", type.getSimpleName(), identity);
        }
        return replaced;
    }

    public String identityOf(T item) {
        validateItem(item);
        final String identity;
        try {
            identity = extractor.identityOf(item);
        } catch (RuntimeException exception) {
            LOGGER.error("Unable to extract identity for {}", type.getSimpleName(), exception);
            throw exception;
        }
        if (identity == null || identity.isBlank()) {
            IllegalArgumentException exception = new IllegalArgumentException(
                    "Identity for " + type.getSimpleName() + " must not be null or blank");
            LOGGER.error("Invalid identity for {}", type.getSimpleName(), exception);
            throw exception;
        }
        return identity.trim();
    }

    public void addAll(Collection<T> items) {
        Objects.requireNonNull(items, "Items must not be null");
        int added = 0;
        for (T item : items) {
            if (addIfAbsentWithoutSuccessLog(item)) {
                added++;
            }
        }
        LOGGER.info("Added {} {} entities to the repository", added, type.getSimpleName());
    }

    public boolean removeByIdentity(String identity) {
        String key = normalizeIdentity(identity);
        T removed = entities.remove(key);
        if (removed == null) {
            LOGGER.warn("No {} found for identity {} during removal", type.getSimpleName(), key);
            return false;
        }

        LOGGER.info("Removed {} with identity {}", type.getSimpleName(), key);
        return true;
    }

    public Optional<T> findByIdentity(String identity) {
        String key = normalizeIdentity(identity);
        T entity = entities.get(key);
        if (entity == null) {
            LOGGER.warn("No {} found for identity {}", type.getSimpleName(), key);
            return Optional.empty();
        }

        LOGGER.info("Found {} with identity {}", type.getSimpleName(), key);
        return Optional.of(entity);
    }

    public List<T> findAll() {
        return List.copyOf(entities.values());
    }

    public List<T> findAllSorted(Comparator<T> comparator) {
        if (comparator == null) {
            IllegalArgumentException exception = new IllegalArgumentException("Comparator must not be null");
            LOGGER.error("Cannot sort {} entities with a null comparator", type.getSimpleName(), exception);
            throw exception;
        }
        try {
            List<T> result = stream().sorted(comparator).toList();
            LOGGER.info("Sorted {} {} entities using the supplied comparator", result.size(),
                    type.getSimpleName());
            return result;
        } catch (RuntimeException exception) {
            LOGGER.error("Unable to sort {} entities", type.getSimpleName(), exception);
            throw exception;
        }
    }

    public List<T> findAllSortedByIdentity(SortOrder order) {
        if (order == null) {
            IllegalArgumentException exception = new IllegalArgumentException("Sort order must not be null");
            LOGGER.error("Cannot sort {} entities with a null sort order", type.getSimpleName(), exception);
            throw exception;
        }
        Comparator<T> comparator = Comparator.comparing(extractor::identityOf);
        if (order == SortOrder.DESC) {
            comparator = comparator.reversed();
        }
        try {
            List<T> result = stream().sorted(comparator).toList();
            LOGGER.info("Sorted {} {} entities by identity in {} order", result.size(),
                    type.getSimpleName(), order);
            return result;
        } catch (RuntimeException exception) {
            LOGGER.error("Unable to sort {} entities by identity", type.getSimpleName(), exception);
            throw exception;
        }
    }

    public Stream<T> stream() {
        return entities.values().stream();
    }

    public int size() {
        return entities.size();
    }

    private boolean addIfAbsentWithoutSuccessLog(T item) {
        String identity = identityOf(item);
        if (entities.putIfAbsent(identity, item) != null) {
            LOGGER.warn("Rejected duplicate {} identity {}", type.getSimpleName(), identity);
            return false;
        }
        return true;
    }

    private void validateItem(T item) {
        if (item == null) {
            IllegalArgumentException exception = new IllegalArgumentException("Item must not be null");
            LOGGER.error("Cannot add a null {} entity", type.getSimpleName(), exception);
            throw exception;
        }
    }

    private String normalizeIdentity(String identity) {
        return identity == null ? "" : identity.trim();
    }
}
