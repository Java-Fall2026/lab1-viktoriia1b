package ua.conference.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ua.conference.json.ObjectMapperFactory;
import ua.conference.model.Event;
import ua.conference.model.Venue;
import ua.conference.repository.EventRepository;
import ua.conference.repository.VenueRepository;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApiServerIntegrationTest {
    private final ObjectMapper mapper = ObjectMapperFactory.createJsonMapper();
    private final HttpClient client = HttpClient.newHttpClient();

    private VenueRepository venues;
    private EventRepository events;
    private ApiServer server;
    private String baseUrl;

    @BeforeEach
    void startServer() throws Exception {
        venues = new VenueRepository();
        venues.addAll(List.of(
                new Venue("HALL-A", "Central Hall", 100),
                new Venue("HALL-B", "Ukrainian Conference Hall", 300),
                new Venue("HALL-C", "Small Studio", 200)));
        events = new EventRepository();
        events.addAll(List.of(
                event("EVT-A", "Java Conference", "TECH", "2026-11-02"),
                event("EVT-B", "Science Forum", "SCIENCE", "2026-11-04")));
        server = new ApiServer(0, events, venues);
        server.start();
        baseUrl = "http://localhost:" + server.port();
    }

    @AfterEach
    void stopServer() throws Exception {
        if (server != null) {
            server.stop();
        }
    }

    @Test
    @DisplayName("Collection GET endpoints return UTF-8 JSON arrays")
    void getsCollectionsAsJsonArrays() throws Exception {
        HttpResponse<String> venueResponse = send("GET", "/api/venues", null, null);
        HttpResponse<String> eventResponse = send("GET", "/api/events", null, null);

        assertEquals(200, venueResponse.statusCode());
        assertEquals(3, mapper.readTree(venueResponse.body()).size());
        assertTrue(venueResponse.headers().firstValue("Content-Type").orElse("")
                .toLowerCase().contains("application/json"));
        assertTrue(venueResponse.headers().firstValue("Content-Type").orElse("")
                .toLowerCase().contains("charset=utf-8"));
        assertEquals(200, eventResponse.statusCode());
        assertEquals(2, mapper.readTree(eventResponse.body()).size());
    }

    @Test
    @DisplayName("GET by identity returns an entity and a structured not-found error")
    void getsExistingAndMissingEntities() throws Exception {
        HttpResponse<String> existing = send("GET", "/api/venues/HALL-A", null, null);
        HttpResponse<String> missing = send("GET", "/api/venues/MISSING", null, null);

        assertEquals(200, existing.statusCode());
        assertEquals("Central Hall", mapper.readTree(existing.body()).get("name").asText());
        assertEquals(404, missing.statusCode());
        assertEquals("Not Found", error(missing).get("error").asText());
        assertEquals(404, error(missing).get("status").asInt());
        assertEquals(0, error(missing).get("violations").size());
    }

    @Test
    @DisplayName("POST creates a venue and returns a usable Location header")
    void createsVenueAndReturnsLocation() throws Exception {
        HttpResponse<String> created = send("POST", "/api/venues",
                venueJson("HALL-D", "New Hall", 250), "application/json");
        String location = created.headers().firstValue("Location").orElseThrow();
        HttpResponse<String> fetched = send("GET", location, null, null);

        assertEquals(201, created.statusCode());
        assertNotNull(location);
        assertEquals(200, fetched.statusCode());
        assertEquals("HALL-D", mapper.readTree(fetched.body()).get("venueCode").asText());
    }

    @Test
    @DisplayName("POST validation returns all field violations without adding an invalid event")
    void rejectsInvalidEventWithAllViolations() throws Exception {
        int initialSize = events.size();
        String body = """
                {
                  "eventCode": "",
                  "title": "",
                  "venue": null,
                  "category": "UNKNOWN",
                  "startDate": "2026-11-10",
                  "endDate": "2026-11-09"
                }
                """;

        HttpResponse<String> response = send("POST", "/api/events", body, "application/json");
        JsonNode error = error(response);
        List<String> fields = new ArrayList<>();
        error.get("violations").forEach(violation -> fields.add(violation.get("field").asText()));

        assertEquals(400, response.statusCode());
        assertTrue(fields.size() >= 7);
        assertTrue(fields.contains("endDate"));
        assertEquals(initialSize, events.size());
    }

    @Test
    @DisplayName("Duplicate POST returns conflict and leaves repository size unchanged")
    void rejectsDuplicateIdentity() throws Exception {
        int initialSize = venues.size();
        HttpResponse<String> response = send("POST", "/api/venues",
                venueJson("HALL-A", "Duplicate Hall", 150), "application/json");

        assertEquals(409, response.statusCode());
        assertEquals("Conflict", error(response).get("error").asText());
        assertEquals(initialSize, venues.size());
    }

    @Test
    @DisplayName("Malformed JSON returns a bad-request error")
    void rejectsMalformedJson() throws Exception {
        HttpResponse<String> response = send("POST", "/api/venues", "{\"venueCode\":",
                "application/json");

        assertEquals(400, response.statusCode());
        assertEquals("Bad Request", error(response).get("error").asText());
        assertEquals(0, error(response).get("violations").size());
    }

    @Test
    @DisplayName("Unsupported content types return unsupported-media-type")
    void rejectsUnsupportedContentType() throws Exception {
        HttpResponse<String> response = send("POST", "/api/venues",
                venueJson("HALL-D", "New Hall", 250), "text/plain");

        assertEquals(415, response.statusCode());
        assertEquals("Unsupported Media Type", error(response).get("error").asText());
    }

    @Test
    @DisplayName("Unknown JSON properties return bad request while createdAt remains ignored")
    void handlesUnknownAndIgnoredJsonProperties() throws Exception {
        HttpResponse<String> unknown = send("POST", "/api/venues",
                """
                {"venueCode":"HALL-X","name":"Unknown Property Hall","capacity":200,"unexpected":true}
                """, "application/json");
        HttpResponse<String> createdAt = send("POST", "/api/venues",
                """
                {"venueCode":"HALL-Y","name":"Created At Hall","capacity":200,"createdAt":"2026-11-02"}
                """, "application/json");

        assertEquals(400, unknown.statusCode());
        assertEquals(201, createdAt.statusCode());
    }

    @Test
    @DisplayName("PUT updates existing venue and event resources")
    void updatesExistingResources() throws Exception {
        HttpResponse<String> venueUpdate = send("PUT", "/api/venues/HALL-A",
                venueJson("HALL-A", "Updated Hall", 125), "application/json");
        HttpResponse<String> eventUpdate = send("PUT", "/api/events/EVT-A",
                eventJson("EVT-A", "Updated Conference", "TECH", "2026-11-02",
                        "2026-11-03", venue("HALL-A", "Central Hall", 100)), "application/json");

        assertEquals(200, venueUpdate.statusCode());
        assertEquals("Updated Hall",
                mapper.readTree(send("GET", "/api/venues/HALL-A", null, null).body())
                        .get("name").asText());
        assertEquals(200, eventUpdate.statusCode());
        assertEquals("Updated Conference",
                mapper.readTree(send("GET", "/api/events/EVT-A", null, null).body())
                        .get("title").asText());
    }

    @Test
    @DisplayName("PUT distinguishes missing resources and mismatched path identities")
    void handlesMissingAndMismatchedPutIdentity() throws Exception {
        HttpResponse<String> missing = send("PUT", "/api/venues/HALL-MISSING",
                venueJson("HALL-MISSING", "Missing Hall", 100), "application/json");
        HttpResponse<String> mismatch = send("PUT", "/api/venues/HALL-A",
                venueJson("HALL-B", "Wrong Identity Hall", 100), "application/json");

        assertEquals(404, missing.statusCode());
        assertEquals(400, mismatch.statusCode());
        assertEquals(3, venues.size());
    }

    @Test
    @DisplayName("DELETE returns no content and removes the resource")
    void deletesResource() throws Exception {
        HttpResponse<String> deleted = send("DELETE", "/api/events/EVT-A", null, null);
        HttpResponse<String> fetched = send("GET", "/api/events/EVT-A", null, null);

        assertEquals(204, deleted.statusCode());
        assertTrue(deleted.body().isEmpty());
        assertEquals(404, fetched.statusCode());
    }

    @Test
    @DisplayName("Unknown routes, extra segments, and unsupported methods return JSON errors")
    void returnsJsonForUnknownRoutesAndUnsupportedMethods() throws Exception {
        HttpResponse<String> unknown = send("GET", "/api/unknown", null, null);
        HttpResponse<String> extra = send("GET", "/api/venues/HALL-A/extra", null, null);
        HttpResponse<String> unsupported = send("DELETE", "/api/venues", null, null);
        HttpResponse<String> unsupportedItem = send("POST", "/api/venues/HALL-A",
                venueJson("HALL-X", "Extra Hall", 100), "application/json");

        assertEquals(404, unknown.statusCode());
        assertEquals(404, extra.statusCode());
        assertEquals(405, unsupported.statusCode());
        assertEquals(405, unsupportedItem.statusCode());
        assertEquals("Method Not Allowed", error(unsupported).get("error").asText());
    }

    @Test
    @DisplayName("Sorting supports ascending and descending order and rejects unknown fields")
    void sortsInBothDirectionsAndRejectsUnknownSortFields() throws Exception {
        HttpResponse<String> ascending = send("GET", "/api/venues?sort=capacity&order=ASC", null, null);
        HttpResponse<String> descending = send("GET", "/api/venues?sort=capacity&order=DESC", null, null);
        HttpResponse<String> invalid = send("GET", "/api/venues?sort=unknown", null, null);

        assertEquals(List.of("HALL-A", "HALL-C", "HALL-B"), venueCodes(ascending));
        assertEquals(List.of("HALL-B", "HALL-C", "HALL-A"), venueCodes(descending));
        assertEquals(400, invalid.statusCode());
    }

    @Test
    @DisplayName("Combined filters, sorting, and pagination return the expected subset")
    void combinesFiltersSortAndPagination() throws Exception {
        HttpResponse<String> response = send("GET",
                "/api/venues?name=Hall&minCapacity=100&maxCapacity=300&sort=capacity&order=ASC&limit=1&offset=1",
                null, null);

        assertEquals(200, response.statusCode());
        assertEquals(List.of("HALL-B"), venueCodes(response));
    }

    @Test
    @DisplayName("Event query filters combine title, category, dates, and pagination")
    void combinesEventFilters() throws Exception {
        HttpResponse<String> response = send("GET",
                "/api/events?title=conference&category=TECH&from=2026-11-01&to=2026-11-03&sort=startDate&limit=1&offset=0",
                null, null);

        assertEquals(200, response.statusCode());
        assertEquals(List.of("EVT-A"), eventCodes(response));
    }

    @Test
    @DisplayName("Invalid query parameters return bad request")
    void rejectsInvalidQueryParameters() throws Exception {
        List<String> paths = List.of(
                "/api/venues?unknown=value",
                "/api/venues?order=SIDEWAYS&sort=capacity",
                "/api/venues?limit=-5",
                "/api/venues?limit=abc",
                "/api/venues?offset=-1",
                "/api/venues?minCapacity=abc",
                "/api/events?from=not-a-date&to=2026-11-02",
                "/api/events?from=2026-11-02");

        List<HttpResponse<String>> responses = paths.stream()
                .map(path -> sendUnchecked("GET", path, null, null))
                .toList();

        assertTrue(responses.stream().allMatch(response -> response.statusCode() == 400));
        assertTrue(responses.stream().allMatch(response -> isApiError(response.body())));
    }

    @Test
    @DisplayName("Stats endpoints return aggregation results")
    void returnsAggregationStatistics() throws Exception {
        HttpResponse<String> venueStats = send("GET", "/api/venues/stats", null, null);
        HttpResponse<String> eventStats = send("GET", "/api/events/stats", null, null);

        assertEquals(600, mapper.readTree(venueStats.body()).get("totalCapacity").asInt());
        assertEquals(3, mapper.readTree(venueStats.body()).get("count").asInt());
        assertEquals(2, mapper.readTree(eventStats.body()).get("count").asInt());
        assertEquals(1, mapper.readTree(eventStats.body()).get("countByCategory").get("TECH").asInt());
    }

    @Test
    @DisplayName("URL-encoded Cyrillic identity and text round-trip without corruption")
    void preservesCyrillicAndEncodedIdentity() throws Exception {
        String eventCode = "Подія 7?";
        HttpResponse<String> created = send("POST", "/api/events",
                eventJson(eventCode, "Конференція Java", "TECH", "2026-12-01",
                        "2026-12-02", venue("HALL-A", "Central Hall", 100)), "application/json");
        String location = created.headers().firstValue("Location").orElseThrow();
        HttpResponse<String> fetched = send("GET", location, null, null);
        JsonNode fetchedEvent = mapper.readTree(fetched.body());

        assertEquals(201, created.statusCode());
        assertEquals(eventCode, fetchedEvent.get("eventCode").asText());
        assertEquals("Конференція Java", fetchedEvent.get("title").asText());
    }

    @Test
    @DisplayName("Concurrent duplicate POST requests create exactly one resource")
    void concurrentDuplicatePostsCreateOneResource() throws Exception {
        String body = venueJson("HALL-RACE", "Concurrent Hall", 180);
        List<CompletableFuture<HttpResponse<String>>> requests =
                java.util.stream.IntStream.range(0, 12)
                        .mapToObj(index -> client.sendAsync(
                                request("POST", "/api/venues", body, "application/json"),
                                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)))
                        .toList();
        CompletableFuture.allOf(requests.toArray(CompletableFuture<?>[]::new))
                .get(15, TimeUnit.SECONDS);
        List<Integer> statuses = requests.stream()
                .map(CompletableFuture::join)
                .map(HttpResponse::statusCode)
                .toList();

        assertEquals(1, statuses.stream().filter(status -> status == 201).count());
        assertEquals(11, statuses.stream().filter(status -> status == 409).count());
        assertEquals(4, venues.size());
    }

    private HttpResponse<String> send(String method, String path, String body, String contentType)
            throws java.io.IOException, InterruptedException {
        return client.send(request(method, path, body, contentType),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> sendUnchecked(String method, String path, String body, String contentType) {
        try {
            return send(method, path, body, contentType);
        } catch (java.io.IOException exception) {
            throw new IllegalStateException("HTTP test request failed", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("HTTP test request was interrupted", exception);
        }
    }

    private HttpRequest request(String method, String path, String body, String contentType) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl + path));
        if (contentType != null) {
            builder.header("Content-Type", contentType);
        }
        HttpRequest.BodyPublisher publisher = body == null
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8);
        return builder.method(method, publisher).build();
    }

    private String venueJson(String code, String name, int capacity) throws JsonProcessingException {
        return mapper.writeValueAsString(venue(code, name, capacity));
    }

    private String eventJson(String code, String title, String category, String startDate,
                             String endDate, Venue venue) throws JsonProcessingException {
        Event event = new Event(code, title, venue, category,
                LocalDate.parse(startDate), LocalDate.parse(endDate));
        return mapper.writeValueAsString(event);
    }

    private static Venue venue(String code, String name, int capacity) {
        return new Venue(code, name, capacity);
    }

    private static Event event(String code, String title, String category, String startDate) {
        LocalDate start = LocalDate.parse(startDate);
        return new Event(code, title, new Venue("HALL-A", "Central Hall", 100),
                category, start, start.plusDays(1));
    }

    private List<String> venueCodes(HttpResponse<String> response) throws JsonProcessingException {
        List<String> codes = new ArrayList<>();
        mapper.readTree(response.body()).forEach(node -> codes.add(node.get("venueCode").asText()));
        return codes;
    }

    private List<String> eventCodes(HttpResponse<String> response) throws JsonProcessingException {
        List<String> codes = new ArrayList<>();
        mapper.readTree(response.body()).forEach(node -> codes.add(node.get("eventCode").asText()));
        return codes;
    }

    private JsonNode error(HttpResponse<String> response) throws JsonProcessingException {
        return mapper.readTree(response.body());
    }

    private boolean isApiError(String body) {
        try {
            JsonNode error = mapper.readTree(body);
            return error.has("status") && error.has("error") && error.has("path")
                    && error.has("violations");
        } catch (JsonProcessingException exception) {
            return false;
        }
    }
}
