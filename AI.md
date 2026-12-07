Act as a Senior Java Software Engineer. Inspect the existing codebase in this repository (from Labs 01–06) and implement **Lab 07: Embedded Jetty Servlets & REST API** for **Variant 9 (Event & Conference Management)**.

Before writing code, inspect `build.gradle`, `src/main/resources/app.properties`, `Venue`, `Event`, `BaseEntity`, `GenericRepository<T>`, `EventRepository`, `VenueRepository`, `FileStorage<T>`, `DataLoader`, and `Main` so that all package names, constructors, Jackson settings, and method signatures integrate seamlessly with the existing codebase.

---

### 1. Domain Context (Variant 9: Event & Conference Management)
Expose REST endpoints for the two entities and repositories from Labs 05–06:
- **`Venue`** (`/api/venues`):
  - `String venueCode` (🔑) — e.g. `"HALL-A"`
  - `String name`
  - `int capacity` (`> 0`)
- **`Event`** (`/api/events`):
  - `String eventCode` (🔑)
  - `String title`
  - `Venue venue`
  - `String category` (`TECH`, `SCIENCE`, `BUSINESS`, `ART`)
  - `LocalDate startDate`
  - `LocalDate endDate` (`>= startDate`)

---

### 2. Dependencies (`build.gradle`)
Add embedded Jetty 12 Servlet support to `build.gradle`:
- `org.eclipse.jetty.ee10:jetty-ee10-servlet` (which brings `jakarta.servlet:jakarta.servlet-api` 6.0)
- **STRICT RULE:** Do NOT add Spring, JAX-RS (Jersey/RESTEasy), Javalin, or any high-level web framework. Implement routing, status codes, filters, and JSON handling directly with Jakarta Servlets and Jackson.

---

### 3. Part 1 — Server, Repository Updates, Servlets & Routes

1. **Enhance `GenericRepository<T>` (Thread-Safety + New Methods)**:
   - Keep all fields in `GenericRepository<T>` strictly `private`.
   - Make `GenericRepository<T>` thread-safe for concurrent `add`, `addIfAbsent`, `replace`, `removeByIdentity`, and read operations (e.g., backed by `ConcurrentHashMap<String, T>` using atomic operations like `putIfAbsent`, `computeIfPresent`, and `remove`, or explicit locking so check-and-act is atomic: two simultaneous `POST` requests with the same identity must produce strictly one `201` and one `409`).
   - Add two public methods:
     - `public boolean replace(T item)` — validates non-null item and non-blank identity; atomically replaces an existing item with the same identity and returns `true`, or returns `false` without adding if no such identity exists.
     - `public String identityOf(T item)` — validates non-null item and extracts its identity via the private `IdentityExtractor<T>` (keep `IdentityExtractor` private).

2. **Configuration (`src/main/resources/app.properties`)**:
   - Add `server.port=8080` and separate output file paths for shutdown persistence (e.g., `venues.export.path=data/venues_saved.json`, `events.export.path=data/events_saved.yaml`) so original `data/venues.json` and `data/events.yaml` (which contain intentional errors) are never overwritten.
   - Reuse the `AppConfig` helper from Lab 06 (`getRequiredProperty("server.port")`, throwing an exception whose message contains the missing key name if absent).

3. **`ApiServer`**:
   - Create `ApiServer`:
     ```java
     public class ApiServer {
         public ApiServer(int port, EventRepository events, VenueRepository venues) { ... }
         public void start() throws Exception { ... }
         public void stop() throws Exception { ... }
         public int port() { ... }
     }
     ```
   - Port `0` tells Jetty to bind to any free ephemeral port; `port()` returns the actual bound port (`ServerConnector.getLocalPort()`).
   - Instantiate a single shared `ObjectMapper`, single `Validator`, single `JsonSupport`, both domain servlets (`EventServlet`, `VenueServlet`), and both filters (`LoggingFilter`, `ErrorHandlingFilter`), registering them on `ServletContextHandler`.
   - Configure Jetty (e.g., via custom `ErrorHandler` or fallback handling) so that unknown paths like `/api/unknown` or unsupported methods return JSON `ApiError` (`404` / `405`) instead of Jetty's default HTML error pages.

4. **Domain Servlets (`VenueServlet` & `EventServlet`)**:
   - Both classes must directly extend `jakarta.servlet.http.HttpServlet` (do NOT create a shared base servlet superclass; extract shared path-parsing or parameter-parsing helpers into standalone utility classes if needed).
   - Inject dependencies via constructors (`public VenueServlet(VenueRepository repository, JsonSupport json)` and `public EventServlet(EventRepository repository, JsonSupport json)`). Zero static singletons, and zero per-request state stored in servlet instance fields.
   - Map `VenueServlet` to `/api/venues/*` and `EventServlet` to `/api/events/*`.

5. **Routes & HTTP Methods (for both `/api/venues` and `/api/events`)**:
   - `GET /api/{entities}` -> `200 OK` with JSON array (or `400` if query parameters are invalid).
   - `GET /api/{entities}/stats` -> `200 OK` with JSON object returning Lab 05 aggregation/grouping statistics (e.g., for venues: total capacity and count; for events: event count grouped by category). Handle `/stats` before `/{id}` lookup.
   - `GET /api/{entities}/{id}` -> `200 OK` with JSON object, or `404 Not Found` (`ApiError`).
   - `POST /api/{entities}` -> `201 Created` with created JSON object and `Location: /api/{entities}/{encodedId}` header, or `400` / `409` / `415`.
   - `PUT /api/{entities}/{id}` -> `200 OK` with updated JSON object, or `400` (validation failure, broken JSON, or body identity does not match `{id}` in URL), `404` (not found), `415` (unsupported media type).
   - `DELETE /api/{entities}/{id}` -> `204 No Content` (empty body), or `404 Not Found`.
   - Unsupported HTTP method on a valid path (e.g., `DELETE /api/venues`, `POST /api/venues/HALL-A`) -> `405 Method Not Allowed` (`ApiError`).
   - Extra nested path segments (e.g., `/api/venues/HALL-A/extra`) -> `404 Not Found` (`ApiError`).
   - Support URL-encoded identities containing spaces, Cyrillic characters, or special symbols (decode path segments properly with UTF-8).

6. **Query Parameters on `GET /api/{entities}`**:
   - `sort` & `order`: delegate to `findAllSorted(...)` from Lab 05 using `SortOrder` (`ASC` / `DESC`). Map `sort` field names via `Map<String, Comparator<T>>` (NO `if`/`switch` chains on field names).
   - Filtering (calling Lab 05 search methods):
     - For `/api/venues`: support `name` (text search), `minCapacity` and/or `maxCapacity` (numeric range search).
     - For `/api/events`: support `title` (text search), `category`, and/or `from` & `to` (`LocalDate` range search).
   - Pagination: `limit` (`> 0`) and `offset` (`>= 0`).
   - All parameters must be combinable in a single request (e.g., `/api/venues?minCapacity=100&sort=capacity&order=DESC&limit=5&offset=0`).
   - Unknown query parameter names, unknown `sort` keys, invalid `order` (`order=SIDEWAYS`), `limit=-5`, `limit=abc`, `offset=-1`, or unparseable numbers/dates must throw an invalid-parameter exception resulting in `400 Bad Request` (`ApiError`), never `500` or silent ignoring.

---

### 4. Part 2 — `JsonSupport`, Validation & `ErrorHandlingFilter`

1. **`JsonSupport` & Shared `ObjectMapper` Configuration**:
   - Extract `ObjectMapper` creation/configuration (ISO-8601 `LocalDate` strings via `JavaTimeModule`, `WRITE_DATES_AS_TIMESTAMPS = false`, ignoring `createdAt`, and failing on unknown JSON properties via `DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES = true`) into one shared factory/helper used by BOTH `FileStorage` (Lab 06) and `JsonSupport`.
   - Implement `JsonSupport`:
     ```java
     public class JsonSupport {
         public JsonSupport(ObjectMapper mapper, Validator validator) { ... }
         public <T> T readValid(HttpServletRequest request, Class<T> type) throws IOException { ... }
         public <T> void write(HttpServletResponse response, int status, T body) throws IOException { ... }
     }
     ```
   - `readValid`: checks `Content-Type` starts with `application/json` (if not, throws exception mapped to `415`), parses JSON body (catching Jackson exceptions and constructor `IllegalArgumentException` and throwing a `400` exception), and validates with `Validator` (including `@ValidDateRange` on `Event`; if violations exist, throws a validation exception carrying all `ConstraintViolation` items mapped to `400`).
   - `write`: sets HTTP status, sets `Content-Type: application/json; charset=UTF-8`, and serializes `body` as UTF-8 JSON.

2. **`ErrorHandlingFilter` & `ApiError`**:
   - Define `public record FieldViolation(String field, String message)` and:
     ```java
     public record ApiError(
         int status,
         String error,
         String message,
         String path,
         List<FieldViolation> violations
     ) {}
     ```
   - Create custom unchecked HTTP exceptions (e.g., `ApiException` with HTTP status, standard English status phrase `error`, Ukrainian user-facing `message`, and optional `List<FieldViolation>`).
   - `ErrorHandlingFilter` (`jakarta.servlet.Filter` mapped to `/*`) wraps `chain.doFilter(...)` in `try-catch` and is the **ONLY** place converting exceptions into HTTP error responses (zero `try-catch` for HTTP status codes inside servlets or `JsonSupport`):
     - Validation failure -> `400` (`"Bad Request"`, Ukrainian message, populated `violations` list).
     - Broken JSON / type mismatch / unknown property / invalid query param / PUT identity mismatch -> `400` (`"Bad Request"`, Ukrainian message, empty `violations`).
     - Resource not found -> `404` (`"Not Found"`, Ukrainian message, empty `violations`).
     - Method not allowed -> `405` (`"Method Not Allowed"`, Ukrainian message, empty `violations`).
     - `DuplicateIdentityException` -> `409` (`"Conflict"`, Ukrainian message, empty `violations`).
     - Wrong `Content-Type` -> `415` (`"Unsupported Media Type"`, Ukrainian message, empty `violations`).
     - Any unexpected `Exception` -> `500` (`"Internal Server Error"`, generic Ukrainian message without stack trace or internal exception text; log the full stack trace ONCE here at `ERROR`).

---

### 5. Part 3 — Logging Filter, `Main`, `requests.http`, Tests & `README.md`

1. **`LoggingFilter` (SLF4J)**:
   - Second `jakarta.servlet.Filter` mapped to `/*` (registered before `ErrorHandlingFilter` so it observes the final HTTP status code set by `ErrorHandlingFilter`, including `500`).
   - Measures duration in milliseconds and logs every request in a single line: HTTP method, request URI (including query string if present), final status code, and duration in `ms`.
   - Log level by status: `2xx` -> `INFO`, `4xx` -> `WARN`, `5xx` -> `ERROR` (without stack trace, since `ErrorHandlingFilter` logs the stack trace).

2. **Update `Main` (Ukrainian console output)**:
   - Read server port and input/export file paths from `app.properties`.
   - Load `data/venues.json` and `data/events.yaml` via `DataLoader` (Lab 06) and print summaries (read, added, rejected).
   - Start `ApiServer` and print the URL where it is listening (`http://localhost:<port>`).
   - Register a JVM shutdown hook (`Runtime.getRuntime().addShutdownHook`) that stops `ApiServer` gracefully and persists both repositories via `FileStorage` to the configured export paths (`venues.export.path`, `events.export.path`).

3. **`requests.http` (at repository root)**:
   - Create an HTTP Client file (`requests.http`) with ready-to-run requests covering:
     - `GET /api/venues` and `GET /api/events` (plain, filtered + sorted + paginated, and `/stats`)
     - `GET /api/venues/{id}` and `GET /api/events/{id}`
     - `POST /api/venues` and `POST /api/events`
     - `PUT /api/venues/{id}` and `PUT /api/events/{id}`
     - `DELETE /api/venues/{id}` and `DELETE /api/events/{id}`
     - Error scenarios: `400` (validation failure with multiple violations + custom `@ValidDateRange`, broken JSON, invalid query param, PUT path/body identity mismatch), `404` (missing ID and unknown path), `405` (unsupported method), `409` (duplicate identity on POST), `415` (wrong `Content-Type`).

4. **JUnit 5 Integration Tests (Minimum 12 tests — cover all 14 scenarios)**:
   - Each test starts a real `ApiServer` on port `0` with fresh repositories and sends HTTP requests using `java.net.http.HttpClient`. Tests must be completely independent of execution order and files in `data/`.
   - Write tests with English `@DisplayName` annotations verifying all 14 scenarios:
     1. `GET` collection: `200`, expected JSON array length, `Content-Type` contains `application/json` and `charset=UTF-8`.
     2. `GET` by identity: `200` for existing entity; `404` with `ApiError` body for missing entity.
     3. `POST` valid object: `201`, `Location` header present, and `GET` to `Location` returns the created object.
     4. `POST` invalid object: `400`, `ApiError.violations` contains expected count of violations including custom `@ValidDateRange`; repository size unchanged.
     5. `POST` duplicate identity: `409` (`ApiError`); repository size unchanged.
     6. `POST` syntactically broken JSON: `400` (not `500`).
     7. `POST` with `Content-Type: text/plain`: `415`.
     8. `PUT`: existing entity returns `200` and updates are visible via `GET`; missing entity returns `404`; mismatched identity between URL path and JSON body returns `400`.
     9. `DELETE`: returns `204`, subsequent `GET` returns `404`.
     10. Unsupported HTTP method returns `405` in `ApiError` format.
     11. `order=ASC` and `order=DESC` produce mutually reversed lists; unknown `sort` value returns `400`.
     12. Range filter + pagination (`limit` & `offset`) returns the expected subset.
     13. Entity with Ukrainian text (`Cyrillic`) survives `POST` and `GET` round-trip intact without encoding corruption.
     14. Concurrency test: multiple threads simultaneously send `POST` with the same identity (via `ExecutorService` / `CompletableFuture` + `HttpClient.sendAsync`) -> strictly one `201`, all others `409`, and repository size increases by `1`.

5. **Update `AI`.md` (for branch `lab7`)**:
   - Add a complete Markdown table of all endpoints for `Venue` and `Event` (HTTP method, path, query parameters, status codes).
   - Document the design decision on unknown JSON fields (`400 Bad Request`) and unknown query parameters (`400 Bad Request`).
   - Add a 2–3 sentence explanation in **Ukrainian** of how `GenericRepository<T>` ensures thread safety under concurrent requests and why separate check-then-act (`findByIdentity` followed by `add`) causes race conditions.
   - Add a placeholder section `## 🤖 Частина про AI` (5–7 sentences in Ukrainian).

---

### 6. Formatting & Language Rules
- **English ONLY** for all Java code, class/method names, comments, Javadoc, `@DisplayName`, exception messages, and `ApiError.error` (e.g., `"Bad Request"`, `"Not Found"`, `"Conflict"`).
- **Ukrainian ONLY** for user-facing strings: `Main` console output, Jakarta Validation annotation `message` attributes, `ApiError.message`, and `README.md` explanations.
- **Zero raw types** and **zero hardcoded ports or file paths** in production code.


## Embedded Jetty, Servlets і REST API

Сервер використовує вбудований Jetty 12 та Jakarta Servlets. Запуск виконується через `Main`; порт і шляхи до файлів задаються в `app.properties`. Приклади запитів для REST-клієнта збережено у [requests.http](./requests.http).

## Ендпоінти

| Метод | Шлях | Параметри запиту | Успішна відповідь | Помилки |
|---|---|---|---|---|
| GET | `/api/venues` | `name`, `minCapacity`, `maxCapacity`, `sort`, `order`, `limit`, `offset` | 200 | 400 |
| GET | `/api/venues/stats` | — | 200 | 400 |
| GET | `/api/venues/{id}` | — | 200 | 404 |
| POST | `/api/venues` | JSON body | 201, `Location` | 400, 409, 415 |
| PUT | `/api/venues/{id}` | JSON body | 200 | 400, 404, 415 |
| DELETE | `/api/venues/{id}` | — | 204 | 404 |
| GET | `/api/events` | `title`, `category`, `from`, `to`, `sort`, `order`, `limit`, `offset` | 200 | 400 |
| GET | `/api/events/stats` | — | 200 | 400 |
| GET | `/api/events/{id}` | — | 200 | 404 |
| POST | `/api/events` | JSON body | 201, `Location` | 400, 409, 415 |
| PUT | `/api/events/{id}` | JSON body | 200 | 400, 404, 415 |
| DELETE | `/api/events/{id}` | — | 204 | 404 |
| будь-який | невідомий маршрут | — | — | 404 |
| непідтримуваний | відомий маршрут | — | — | 405 |

Невідомі поля JSON відхиляються з `400 Bad Request`, щоб помилки у структурі тіла не ігнорувалися. Невідомі параметри запиту, значення сортування чи некоректні значення фільтрів також повертають `400 Bad Request`.

## Потокобезпечність

`GenericRepository<T>` зберігає записи в `ConcurrentHashMap`, а `putIfAbsent` атомарно гарантує, що серед одночасних запитів із тим самим ідентифікатором лише один додасть запис. Окремі виклики `findByIdentity` і `add` не є атомарною операцією: кілька потоків можуть одночасно не знайти запис і потім усі спробувати його додати.

## 🤖 AI

Для цієї роботи AI отримав завдання реалізувати REST API для майданчиків і подій на вбудованих Jetty та Jakarta Servlets. У промпті були задані CRUD-маршрути, фільтри, сортування, пагінація, формати помилок і потокобезпечність репозиторію. Також вимагалися інтеграційні тести з реальним HTTP-сервером та приклади запитів у `requests.http`. Вручну слід перевірити правильність HTTP-статусів і структури `ApiError` для кожного класу помилок. Перевірте конкуренцію POST-запитів з однаковою ідентичністю та роботу URL-кодування для кирилиці й пробілів. Запустіть повний Gradle build і пройдіть приклади запитів на локальному сервері. За потреби уточніть тексти відповідей і перелік параметрів відповідно до вимог викладача.
