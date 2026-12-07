package ua.conference.api;

import java.util.List;

public final class ApiException extends RuntimeException {
    private final int status;
    private final String error;
    private final String userMessage;
    private final List<FieldViolation> violations;

    public ApiException(int status, String error, String userMessage, List<FieldViolation> violations) {
        super(error);
        this.status = status;
        this.error = error;
        this.userMessage = userMessage;
        this.violations = List.copyOf(violations);
    }

    public ApiException(int status, String error, String userMessage, List<FieldViolation> violations,
                        Throwable cause) {
        super(error, cause);
        this.status = status;
        this.error = error;
        this.userMessage = userMessage;
        this.violations = List.copyOf(violations);
    }

    public int status() {
        return status;
    }

    public String error() {
        return error;
    }

    public String userMessage() {
        return userMessage;
    }

    public List<FieldViolation> violations() {
        return violations;
    }

    public static ApiException badRequest(String message) {
        return new ApiException(400, "Bad Request", message, List.of());
    }

    public static ApiException notFound(String message) {
        return new ApiException(404, "Not Found", message, List.of());
    }

    public static ApiException methodNotAllowed(String message) {
        return new ApiException(405, "Method Not Allowed", message, List.of());
    }

    public static ApiException unsupportedMediaType(String message) {
        return new ApiException(415, "Unsupported Media Type", message, List.of());
    }

    public static ApiException validation(List<FieldViolation> violations) {
        return new ApiException(400, "Bad Request", "Дані запиту не пройшли перевірку", violations);
    }
}
