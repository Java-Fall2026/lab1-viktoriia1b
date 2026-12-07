package ua.conference.api;

import jakarta.servlet.http.HttpServletRequest;
import ua.conference.repository.SortOrder;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Map;
import java.util.Set;

public final class QueryParameters {
    private final Map<String, String> values;

    private QueryParameters(Map<String, String> values) {
        this.values = Map.copyOf(values);
    }

    public static QueryParameters parse(HttpServletRequest request, Set<String> allowedNames) {
        Map<String, String> values = request.getParameterMap().entrySet().stream()
                .map(entry -> {
                    if (!allowedNames.contains(entry.getKey())) {
                        throw invalid("Невідомий параметр запиту: " + entry.getKey());
                    }
                    String[] parameterValues = entry.getValue();
                    if (parameterValues == null || parameterValues.length != 1) {
                        throw invalid("Параметр запиту має бути вказаний один раз: " + entry.getKey());
                    }
                    return Map.entry(entry.getKey(), parameterValues[0]);
                })
                .collect(java.util.stream.Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
        return new QueryParameters(values);
    }

    public boolean has(String name) {
        return values.containsKey(name);
    }

    public String optional(String name) {
        return values.get(name);
    }

    public String requiredNonBlank(String name) {
        String value = values.get(name);
        if (value == null || value.isBlank()) {
            throw invalid("Параметр не може бути порожнім: " + name);
        }
        return value.trim();
    }

    public int integer(String name, int defaultValue, int minimum) {
        String value = values.get(name);
        if (value == null) {
            return defaultValue;
        }
        try {
            int parsed = Integer.parseInt(value);
            if (parsed < minimum) {
                throw invalid("Параметр має бути не меншим за " + minimum + ": " + name);
            }
            return parsed;
        } catch (NumberFormatException exception) {
            throw invalid("Параметр має містити ціле число: " + name);
        }
    }

    public LocalDate date(String name) {
        String value = requiredNonBlank(name);
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException exception) {
            throw invalid("Параметр має містити дату у форматі ISO: " + name);
        }
    }

    public SortOrder order() {
        String value = values.get("order");
        if (value == null) {
            return SortOrder.ASC;
        }
        try {
            return SortOrder.valueOf(value.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw invalid("Параметр order має бути ASC або DESC");
        }
    }

    public static ApiException invalid(String message) {
        return ApiException.badRequest(message);
    }
}
