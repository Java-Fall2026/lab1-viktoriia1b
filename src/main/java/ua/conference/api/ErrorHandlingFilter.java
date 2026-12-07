package ua.conference.api;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.conference.repository.DuplicateIdentityException;

import java.io.IOException;
import java.util.List;
import java.util.Objects;

public final class ErrorHandlingFilter implements Filter {
    private static final Logger LOGGER = LoggerFactory.getLogger(ErrorHandlingFilter.class);

    private final JsonSupport json;

    public ErrorHandlingFilter(JsonSupport json) {
        this.json = Objects.requireNonNull(json, "JSON support must not be null");
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;
        try {
            chain.doFilter(request, response);
        } catch (ApiException exception) {
            writeError(httpRequest, httpResponse, exception.status(), exception.error(),
                    exception.userMessage(), exception.violations());
        } catch (DuplicateIdentityException exception) {
            writeError(httpRequest, httpResponse, 409, "Conflict",
                    "Запис із таким ідентифікатором уже існує", List.of());
        } catch (Exception exception) {
            LOGGER.error("Unhandled API exception for {}", httpRequest.getRequestURI(), exception);
            if (!httpResponse.isCommitted()) {
                httpResponse.reset();
                writeError(httpRequest, httpResponse, 500, "Internal Server Error",
                        "Внутрішня помилка сервера", List.of());
            }
        }
    }

    private void writeError(HttpServletRequest request, HttpServletResponse response,
                            int status, String error, String message, List<FieldViolation> violations)
            throws IOException {
        json.write(response, status,
                new ApiError(status, error, message, request.getRequestURI(), violations));
    }
}
