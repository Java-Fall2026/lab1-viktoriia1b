package ua.conference.repository;

@FunctionalInterface
public interface IdentityExtractor<T> {
    String extract(T entity);
}
