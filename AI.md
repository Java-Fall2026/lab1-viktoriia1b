Act as a Senior Java Software Engineer. Inspect the existing codebase in this repository (from Labs 01–05) and implement **Lab 06: Files, Serialization, and Validation** for **Variant 9 (Event & Conference Management)**.

Before writing code, inspect `build.gradle`, the existing domain classes (`Participant`, `Venue`, `Event`, `EventRegistration`, `BaseEntity`), `GenericRepository<T>`, `EventRepository`, `VenueRepository`, and `Main` so that all package names, constructors, and method signatures align seamlessly with the existing repository.

---

### 1. Domain Context (Variant 9: Event & Conference Management)
Work with the two domain entities and repositories from Lab 05 (`Venue` / `VenueRepository` and `Event` / `EventRepository`):
- **`Venue`**:
  - `String venueCode` (🔑) — not blank, e.g. `"HALL-A"`
  - `String name` — not blank
  - `int capacity` — strictly `> 0`
- **`Event`**:
  - `String eventCode` (🔑) — not blank
  - `String title` — not blank
  - `Venue venue` — not null
  - `String category` — allowed values: `TECH`, `SCIENCE`, `BUSINESS`, `ART`
  - `LocalDate startDate` — not null
  - `LocalDate endDate` — not null; `>= startDate`

---

### 2. Dependencies (`build.gradle`)
Add the required dependencies to `build.gradle` (use matching Jackson 2.x versions):
- `com.fasterxml.jackson.core:jackson-databind`
- `com.fasterxml.jackson.dataformat:jackson-dataformat-yaml`
- `com.fasterxml.jackson.datatype:jackson-datatype-jsr310`
- `org.hibernate.validator:hibernate-validator` (which brings `jakarta.validation:jakarta.validation-api`)
- `org.glassfish.expressly:expressly` (required Expression Language implementation for Hibernate Validator)

---

### 3. Part 1 — Files, `FileStorage<T>`, and `Properties` Configuration

1. **Data Files in `data/` (at repository root)**:
   Hand-craft three realistic data files in `data/`:
   - `data/venues.json`: at least **15 records**, including:
     - at least **3 invalid records**, each violating a *different* validation rule (e.g., blank `venueCode`, invalid `venueCode` pattern/size, non-positive `capacity`);
     - at least **1 duplicate** `venueCode`.
   - `data/events.yaml`: at least **15 records** with dates formatted as ISO strings (`2026-11-02`, never arrays of numbers), including:
     - at least **3 invalid records**, each violating a *different* validation rule (e.g., blank `title`, invalid `category`, `endDate` earlier than `startDate` violating the custom annotation);
     - at least **1 duplicate** `eventCode`.
   - `data/broken.json`: a JSON file with a deliberate syntax error (e.g., missing closing brace or trailing malformed token).

2. **`DataFormat` & Generic `FileStorage<T>`**:
   - Create `public enum DataFormat { JSON, YAML }` with a static helper `fromPath(Path file)` that detects `.json`, `.yaml`, and `.yml` (case-insensitive) and throws `IllegalArgumentException` for any unknown or missing file extension.
   - Create a single generic class (do NOT create separate JSON/YAML storage classes):
     ```java
     public class FileStorage<T> {
         public FileStorage(Class<T> type) { ... }
         public List<T> load(Path file) throws IOException { ... }
         public void save(Path file, List<T> items) throws IOException { ... }
     }
     ```
   - Configure Jackson (`ObjectMapper` for JSON and `YAMLMapper` / `YAMLFactory` for YAML) with `JavaTimeModule` and `SerializationFeature.WRITE_DATES_AS_TIMESTAMPS = false` so `LocalDate` values serialize and deserialize strictly as ISO-8601 strings (`"2026-11-02"`). Ensure `createdAt` from `BaseEntity` does not break Jackson deserialization or `equals` comparisons (e.g., configure `@JsonCreator` / `@JsonProperty` and `@JsonIgnore` on `createdAt` if appropriate).

3. **Configuration via `src/main/resources/app.properties`**:
   - Define keys for all file paths (e.g., `venues.input.path=data/venues.json`, `events.input.path=data/events.yaml`, `broken.input.path=data/broken.json`, `venues.output.path=data/venues_exported.json`).
   - Create a configuration helper (e.g., `AppConfig`) that loads `app.properties` from classpath/resources and exposes `getRequiredProperty(String key)`.
   - If a requested key is missing or blank, throw an exception (e.g., `IllegalStateException` or `IllegalArgumentException`) whose message **explicitly contains the missing key name**.
   - **STRICT RULE:** Zero hardcoded file paths in `Main` or production classes (only in `app.properties` and `@TempDir` in tests).

---

### 4. Part 2 — Jakarta Validation (Standard & Custom Cross-Field Annotations)

1. **Standard Annotations (minimum 5 distinct annotations with Ukrainian messages)**:
   Annotate fields of `Venue` and `Event` using at least 5 different Jakarta Validation annotations, each with an explicit **Ukrainian** `message`:
   - On `Venue`:
     - `venueCode`: `@NotBlank(message = "...")`, `@Pattern(regexp = "^[A-Z0-9-]+$", message = "...")`
     - `name`: `@NotBlank(message = "...")`, `@Size(min = 2, max = 100, message = "...")`
     - `capacity`: `@Positive(message = "...")`, `@Max(value = 100000, message = "...")`
   - On `Event`:
     - `eventCode`: `@NotBlank(message = "...")`, `@Size(min = 3, max = 30, message = "...")`
     - `title`: `@NotBlank(message = "...")`, `@Size(min = 3, max = 150, message = "...")`
     - `venue`: `@NotNull(message = "...")`
     - `category`: `@NotBlank(message = "...")`, `@Pattern(regexp = "^(?i)(TECH|SCIENCE|BUSINESS|ART)$", message = "...")`
     - `startDate`: `@NotNull(message = "...")`
     - `endDate`: `@NotNull(message = "...")`
   - **Constructor Refactoring:** Remove manual `IllegalArgumentException` validation checks from `Venue` and `Event` constructors that duplicate these annotations so Jackson can instantiate objects from files and allow Jakarta `Validator` to collect *all* violations per object rather than failing fast during deserialization. Keep safe normalization (e.g., trimming/uppercasing non-null strings) in constructors.

2. **Custom Cross-Field Annotation (`@ValidDateRange`)**:
   - Create a class-level constraint annotation `@ValidDateRange` (`@Target(ElementType.TYPE)`, `@Retention(RetentionPolicy.RUNTIME)`, `@Constraint(validatedBy = ValidDateRangeValidator.class)`) with a **Ukrainian** default message (e.g., `"Дата завершення події має бути не раніше дати початку"`).
   - Implement `ValidDateRangeValidator implements ConstraintValidator<ValidDateRange, Event>`: return `true` if `event == null`, `event.getStartDate() == null`, or `event.getEndDate() == null` (letting `@NotNull` report null fields), and otherwise check `!event.getEndDate().isBefore(event.getStartDate())`.
   - Apply `@ValidDateRange` on `Event`.

---

### 5. Part 3 — Loading with Rejection (`DataLoader`, `LoadResult`), Logging, Tests & `Main`

1. **`LoadResult` & `DataLoader`**:
   - Define `public record RejectedRecord(int recordNumber, String field, String message)` (or group all violations per rejected record cleanly) and `public record LoadResult(int readCount, int addedCount, List<RejectedRecord> rejected)`.
   - Implement `DataLoader`:
     - Reads items using `FileStorage<T>`.
     - Validates each item (1-based record index) using `jakarta.validation.Validator`. If invalid, records **all** `ConstraintViolation<T>` entries (record number in file, property path/field, Ukrainian message) as rejected—not just the first violation—and skips adding the item.
     - Attempts to add valid items to `GenericRepository<T>`. If `DuplicateIdentityException` is thrown, catches it and records a rejected entry for that record number and identity field rather than crashing.
     - If `FileStorage.load(file)` fails due to `IOException` (missing file or JSON/YAML syntax error), catches the exception, logs it at `ERROR`, and returns a `LoadResult` describing the file-level failure so loading of other files continues uninterrupted.
     - **No file in `data/` may crash the program.**

2. **SLF4J Logging (3 levels: `INFO`, `WARN`, `ERROR`)**:
   - `INFO`: Per-file summary logging how many records were read, added, and rejected.
   - `WARN`: Separate log line for each rejected record (record number, field, reason).
   - `ERROR`: File read/parse failure (syntax error in `broken.json` or missing file), including the exception.

3. **JUnit 5 Tests (Minimum 10 tests, using `@TempDir` — NEVER `data/`)**:
   Write at least 10 JUnit 5 tests with English `@DisplayName` annotations verifying:
   1. JSON round-trip: `FileStorage.save` followed by `load` returns an equal list.
   2. YAML round-trip: `FileStorage.save` followed by `load` returns an equal list.
   3. Saved file serializes `LocalDate` as an ISO string (`"2026-11-02"`), verified by reading raw file content.
   4. Unknown file extension in `FileStorage` throws an exception.
   5. Parameterized/individual tests verifying every standard Jakarta Validation annotation catches invalid values and reports the expected field name.
   6. Custom annotation `@ValidDateRange`: valid `Event` passes validation (`violations.isEmpty()`), while `Event` with `endDate < startDate` fails validation.
   7. `DataLoader` with invalid records: repository contains only valid items; `LoadResult` reports exact rejected count and captures multiple violations on a single invalid record.
   8. Duplicate identity in input file is recorded in `LoadResult.rejected()` and does not throw an exception out of `DataLoader`.
   9. Syntactically broken JSON file and non-existent file do not crash `DataLoader` (returns `LoadResult` cleanly).
   10. Missing key in `Properties` configuration throws an exception whose message contains the missing key name.

4. **Update `Main` (Ukrainian console output)**:
   Demonstrate all 7 required steps:
   1. Read configuration from `app.properties`.
   2. Load both domain files (`venues` and `events`) via `DataLoader` and print summaries (read, added, rejected).
   3. Print all rejected records — one line per rejected record.
   4. Attempt to load `broken.json` and show that the program handles it gracefully.
   5. Modify repository contents (e.g., add a new venue or remove an existing one) and save to the output file configured in `app.properties`.
   6. Reload the saved file via `FileStorage` and verify/print that its contents match the repository.
   7. Demonstrate SLF4J logging across `INFO`, `WARN`, and `ERROR`.

5. **Update `AI`.md` (for branch `lab6`)**:
   - Add a 2–3 sentence explanation in **Ukrainian** justifying which validation checks were removed from constructors vs kept, considering how Jackson instantiates objects from files.
   - Add a placeholder section `## 🤖 Частина про AI` (5–7 sentences in Ukrainian).

---

### 6. Formatting & Language Rules
- **English ONLY** for all code, class/method names, comments, Javadoc, `@DisplayName`, and exception messages.
- **Ukrainian ONLY** for user-facing console output in `Main`, Jakarta Validation annotation `message` attributes, and `README.md` explanations.
- **Zero raw types** and **zero hardcoded file paths** in source code.

## Лабораторна робота №6 — обґрунтування валідації

Із конструкторів `Venue` та `Event` прибрано перевірки, які дублюють Jakarta Validation, щоб Jackson міг створити об’єкт і валідатор міг зібрати всі порушення для одного запису. У конструкторах залишено лише безпечне обрізання пробілів і нормалізацію категорії; правила обов’язковості, формату, меж чисел та узгодженості дат перевіряються анотаціями.

## AI

Для Лабораторної роботи №6 AI отримав запит реалізувати серіалізацію JSON/YAML, конфігурацію шляхів і перевірку Venue та Event для варіанта 9. У промпті також вимагалися обробка помилкових записів і дублікатів, журналювання, демонстрація в `Main` та щонайменше десять тестів із тимчасовими файлами. Вручну перевірте, що всі порушення одного об’єкта потрапляють до результату завантаження. Переконайтеся, що дати у файлах і після серіалізації мають формат ISO, а некоректний файл не зупиняє обробку інших даних. Запустіть повний набір тестів і перевірте фактичні підсумки читання, додавання та відхилення записів. За потреби уточніть тестові дані, тексти повідомлень і приклади відповідно до вимог викладача.