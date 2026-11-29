package ua.conference.repository;

public class DuplicateIdentityException extends IllegalStateException {
    public DuplicateIdentityException(String identity, Class<?> type) {
        super("Identity '" + identity + "' is already registered for " + type.getSimpleName());
    }
}
