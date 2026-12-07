package ua.conference.api;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import ua.conference.model.Venue;
import ua.conference.repository.SortOrder;
import ua.conference.repository.VenueRepository;

import java.io.IOException;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public final class VenueServlet extends HttpServlet {
    private static final String SERVLET_PATH = "/api/venues";
    private static final Set<String> COLLECTION_PARAMETERS =
            Set.of("name", "minCapacity", "maxCapacity", "sort", "order", "limit", "offset");

    private final VenueRepository repository;
    private final JsonSupport json;
    private final Map<String, Comparator<Venue>> sortComparators;

    public VenueServlet(VenueRepository repository, JsonSupport json) {
        this.repository = Objects.requireNonNull(repository, "Venue repository must not be null");
        this.json = Objects.requireNonNull(json, "JSON support must not be null");
        this.sortComparators = Map.of(
                "venueCode", Comparator.comparing(Venue::venueCode),
                "name", Comparator.comparing(Venue::name, String.CASE_INSENSITIVE_ORDER),
                "capacity", Comparator.comparingInt(Venue::capacity));
    }

    @Override
    protected void service(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        List<String> segments = PathSegments.parse(request, SERVLET_PATH);
        if (segments.size() > 1) {
            throw ApiException.notFound("Маршрут не знайдено");
        }
        switch (request.getMethod()) {
            case "GET" -> doGet(request, response);
            case "POST" -> doPost(request, response);
            case "PUT" -> doPut(request, response);
            case "DELETE" -> doDelete(request, response);
            default -> throw ApiException.methodNotAllowed("HTTP-метод не підтримується для цього маршруту");
        }
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        List<String> segments = PathSegments.parse(request, SERVLET_PATH);
        if (segments.isEmpty()) {
            json.write(response, HttpServletResponse.SC_OK, findCollection(request));
            return;
        }
        String identity = segments.get(0);
        if ("stats".equals(identity)) {
            QueryParameters.parse(request, Set.of());
            json.write(response, HttpServletResponse.SC_OK,
                    Map.of("count", repository.size(), "totalCapacity", repository.getTotalCapacity()));
            return;
        }
        Venue venue = repository.findByIdentity(identity)
                .orElseThrow(() -> ApiException.notFound("Майданчик не знайдено"));
        json.write(response, HttpServletResponse.SC_OK, venue);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (!PathSegments.parse(request, SERVLET_PATH).isEmpty()) {
            throw ApiException.methodNotAllowed("POST дозволено лише для колекції майданчиків");
        }
        Venue venue = json.readValid(request, Venue.class);
        repository.add(venue);
        response.setHeader("Location", SERVLET_PATH + "/" + PathSegments.encode(repository.identityOf(venue)));
        json.write(response, HttpServletResponse.SC_CREATED, venue);
    }

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response) throws IOException {
        List<String> segments = PathSegments.parse(request, SERVLET_PATH);
        if (segments.isEmpty() || "stats".equals(segments.get(0))) {
            throw ApiException.methodNotAllowed("PUT потребує ідентифікатор майданчика");
        }
        String identity = segments.get(0);
        Venue venue = json.readValid(request, Venue.class);
        if (!repository.identityOf(venue).equals(identity)) {
            throw ApiException.badRequest("Ідентифікатор у тілі не збігається з ідентифікатором у шляху");
        }
        if (!repository.replace(venue)) {
            throw ApiException.notFound("Майданчик не знайдено");
        }
        json.write(response, HttpServletResponse.SC_OK, venue);
    }

    @Override
    protected void doDelete(HttpServletRequest request, HttpServletResponse response) {
        List<String> segments = PathSegments.parse(request, SERVLET_PATH);
        if (segments.isEmpty() || "stats".equals(segments.get(0))) {
            throw ApiException.methodNotAllowed("DELETE потребує ідентифікатор майданчика");
        }
        if (!repository.removeByIdentity(segments.get(0))) {
            throw ApiException.notFound("Майданчик не знайдено");
        }
        response.setStatus(HttpServletResponse.SC_NO_CONTENT);
    }

    private List<Venue> findCollection(HttpServletRequest request) {
        QueryParameters query = QueryParameters.parse(request, COLLECTION_PARAMETERS);
        List<Venue> matches = repository.findAll();
        if (query.has("name")) {
            Set<Venue> byName = new HashSet<>(repository.findByNameContaining(query.requiredNonBlank("name")));
            matches = matches.stream().filter(byName::contains).toList();
        }

        if (query.has("minCapacity") || query.has("maxCapacity")) {
            int minimum = query.integer("minCapacity", 1, 0);
            int maximum = query.integer("maxCapacity", Integer.MAX_VALUE, 0);
            if (minimum > maximum) {
                throw QueryParameters.invalid("Мінімальна місткість не може перевищувати максимальну");
            }
            Set<Venue> byCapacity = new HashSet<>(repository.findByCapacityBetween(minimum, maximum));
            matches = matches.stream().filter(byCapacity::contains).toList();
        }
        return sortAndPaginate(matches, query);
    }

    private List<Venue> sortAndPaginate(List<Venue> matches, QueryParameters query) {
        List<Venue> ordered = matches;
        if (query.has("sort")) {
            String sortField = query.requiredNonBlank("sort");
            Comparator<Venue> comparator = sortComparators.get(sortField);
            if (comparator == null) {
                throw QueryParameters.invalid("Невідоме поле сортування: " + sortField);
            }
            if (query.order() == SortOrder.DESC) {
                comparator = comparator.reversed();
            }
            Set<Venue> matchingSet = new HashSet<>(matches);
            ordered = repository.findAllSorted(comparator).stream()
                    .filter(matchingSet::contains)
                    .toList();
        } else if (query.has("order")) {
            throw QueryParameters.invalid("Параметр order потребує параметр sort");
        }
        int limit = query.integer("limit", Integer.MAX_VALUE, 1);
        int offset = query.integer("offset", 0, 0);
        return ordered.stream().skip(offset).limit(limit).toList();
    }
}
