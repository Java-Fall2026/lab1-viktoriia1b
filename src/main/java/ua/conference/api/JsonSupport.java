package ua.conference.api;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public final class JsonSupport {
    private final ObjectMapper mapper;
    private final Validator validator;

    public JsonSupport(ObjectMapper mapper, Validator validator) {
        this.mapper = Objects.requireNonNull(mapper, "Object mapper must not be null");
        this.validator = Objects.requireNonNull(validator, "Validator must not be null");
    }

    public <T> T readValid(HttpServletRequest request, Class<T> type) throws IOException {
        String contentType = request.getContentType();
        if (contentType == null
                || !contentType.split(";", 2)[0].trim().toLowerCase(Locale.ROOT).equals("application/json")) {
            throw ApiException.unsupportedMediaType("Потрібно надіслати дані у форматі application/json");
        }

        final T value;
        try {
            value = mapper.readValue(request.getInputStream(), type);
        } catch (JsonProcessingException | IllegalArgumentException exception) {
            throw new ApiException(400, "Bad Request", "Тіло запиту містить некоректний JSON",
                    List.of(), exception);
        }
        if (value == null) {
            throw ApiException.badRequest("Тіло запиту не може бути порожнім");
        }

        List<FieldViolation> violations = validator.validate(value).stream()
                .sorted(Comparator.comparing(violation -> violation.getPropertyPath().toString()))
                .map(JsonSupport::toFieldViolation)
                .toList();
        if (!violations.isEmpty()) {
            throw ApiException.validation(violations);
        }
        return value;
    }

    public <T> void write(HttpServletResponse response, int status, T body) throws IOException {
        response.setStatus(status);
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json; charset=UTF-8");
        mapper.writeValue(response.getOutputStream(), body);
    }

    private static FieldViolation toFieldViolation(ConstraintViolation<?> violation) {
        return new FieldViolation(violation.getPropertyPath().toString(), violation.getMessage());
    }
}
