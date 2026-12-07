package ua.conference.api;

import jakarta.servlet.http.HttpServletRequest;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

public final class PathSegments {
    private PathSegments() {
    }

    public static List<String> parse(HttpServletRequest request, String servletPath) {
        String prefix = request.getContextPath() + servletPath;
        String requestUri = request.getRequestURI();
        if (!requestUri.startsWith(prefix)) {
            throw ApiException.notFound("Маршрут не знайдено");
        }
        String remainder = requestUri.substring(prefix.length());
        if (remainder.isEmpty() || remainder.equals("/")) {
            return List.of();
        }
        if (!remainder.startsWith("/")) {
            throw ApiException.notFound("Маршрут не знайдено");
        }
        try {
            return Arrays.stream(remainder.substring(1).split("/", -1))
                    .map(PathSegments::decode)
                    .toList();
        } catch (IllegalArgumentException exception) {
            throw new ApiException(400, "Bad Request", "Шлях містить некоректне кодування",
                    List.of(), exception);
        }
    }

    public static String encode(String identity) {
        return URLEncoder.encode(identity, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static String decode(String segment) {
        return URLDecoder.decode(segment.replace("+", "%2B"), StandardCharsets.UTF_8);
    }
}
