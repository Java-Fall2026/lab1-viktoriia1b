package ua.conference.api;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import ua.conference.model.Event;
import ua.conference.repository.EventRepository;
import ua.conference.repository.SortOrder;

import java.io.IOException;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public final class EventServlet extends HttpServlet {
    private static final String SERVLET_PATH = "/api/events";
    private static final Set<String> CATEGORIES = Set.of("TECH", "SCIENCE", "BUSINESS", "ART");
    private static final Set<String> COLLECTION_PARAMETERS =
            Set.of("title", "category", "from", "to", "sort", "order", "limit", "offset");

    private final EventRepository repository;
    private final JsonSupport json;
    private final Map<String, Comparator<Event>> sortComparators;

    public EventServlet(EventRepository repository, JsonSupport json) {
        this.repository = Objects.requireNonNull(repository, "Event repository must not be null");
        this.json = Objects.requireNonNull(json, "JSON support must not be null");
        this.sortComparators = Map.of(
                "eventCode", Comparator.comparing(Event::getEventCode),
                "title", Comparator.comparing(Event::getTitle, String.CASE_INSENSITIVE_ORDER),
                "category", Comparator.comparing(Event::getCategory),
                "startDate", Comparator.comparing(Event::getStartDate),
                "endDate", Comparator.comparing(Event::getEndDate));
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
                    Map.of("count", repository.size(), "countByCategory", repository.countEventsByCategory()));
            return;
        }
        Event event = repository.findByIdentity(identity)
                .orElseThrow(() -> ApiException.notFound("Подію не знайдено"));
        json.write(response, HttpServletResponse.SC_OK, event);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (!PathSegments.parse(request, SERVLET_PATH).isEmpty()) {
            throw ApiException.methodNotAllowed("POST дозволено лише для колекції подій");
        }
        Event event = json.readValid(request, Event.class);
        repository.add(event);
        response.setHeader("Location", SERVLET_PATH + "/" + PathSegments.encode(repository.identityOf(event)));
        json.write(response, HttpServletResponse.SC_CREATED, event);
    }

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response) throws IOException {
        List<String> segments = PathSegments.parse(request, SERVLET_PATH);
        if (segments.isEmpty() || "stats".equals(segments.get(0))) {
            throw ApiException.methodNotAllowed("PUT потребує ідентифікатор події");
        }
        String identity = segments.get(0);
        Event event = json.readValid(request, Event.class);
        if (!repository.identityOf(event).equals(identity)) {
            throw ApiException.badRequest("Ідентифікатор у тілі не збігається з ідентифікатором у шляху");
        }
        if (!repository.replace(event)) {
            throw ApiException.notFound("Подію не знайдено");
        }
        json.write(response, HttpServletResponse.SC_OK, event);
    }

    @Override
    protected void doDelete(HttpServletRequest request, HttpServletResponse response) {
        List<String> segments = PathSegments.parse(request, SERVLET_PATH);
        if (segments.isEmpty() || "stats".equals(segments.get(0))) {
            throw ApiException.methodNotAllowed("DELETE потребує ідентифікатор події");
        }
        if (!repository.removeByIdentity(segments.get(0))) {
            throw ApiException.notFound("Подію не знайдено");
        }
        response.setStatus(HttpServletResponse.SC_NO_CONTENT);
    }

    private List<Event> findCollection(HttpServletRequest request) {
        QueryParameters query = QueryParameters.parse(request, COLLECTION_PARAMETERS);
        List<Event> matches = repository.findAll();
        if (query.has("title")) {
            Set<Event> byTitle = new HashSet<>(repository.findByTitleContaining(query.requiredNonBlank("title")));
            matches = matches.stream().filter(byTitle::contains).toList();
        }
        if (query.has("category")) {
            String category = query.requiredNonBlank("category").toUpperCase(java.util.Locale.ROOT);
            if (!CATEGORIES.contains(category)) {
                throw QueryParameters.invalid("Невідома категорія події: " + category);
            }
            Set<Event> byCategory = new HashSet<>(repository.findByCategory(category));
            matches = matches.stream().filter(byCategory::contains).toList();
        }
        if (query.has("from") != query.has("to")) {
            throw QueryParameters.invalid("Параметри from і to потрібно вказувати разом");
        }
        if (query.has("from")) {
            LocalDate from = query.date("from");
            LocalDate to = query.date("to");
            if (from.isAfter(to)) {
                throw QueryParameters.invalid("Початкова дата не може бути пізніше кінцевої");
            }
            Set<Event> byDate = new HashSet<>(repository.findByStartDateBetween(from, to));
            matches = matches.stream().filter(byDate::contains).toList();
        }
        return sortAndPaginate(matches, query);
    }

    private List<Event> sortAndPaginate(List<Event> matches, QueryParameters query) {
        List<Event> ordered = matches;
        if (query.has("sort")) {
            String sortField = query.requiredNonBlank("sort");
            Comparator<Event> comparator = sortComparators.get(sortField);
            if (comparator == null) {
                throw QueryParameters.invalid("Невідоме поле сортування: " + sortField);
            }
            if (query.order() == SortOrder.DESC) {
                comparator = comparator.reversed();
            }
            Set<Event> matchingSet = new HashSet<>(matches);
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
