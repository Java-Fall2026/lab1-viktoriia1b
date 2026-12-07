Act as a Senior Java Software Engineer. Inspect the existing codebase in this repository (from Labs 01–04) and implement **Lab 05: Comparable, Comparator, and Stream API** for **Variant 9 (Event & Conference Management)**.

Before writing code, inspect the existing domain classes/records (`Participant`, `Venue`, `Event`, `EventRegistration`), `GenericRepository<T>`, `IdentityExtractor<T>`, and `Main` so that all method signatures, package names, and accessor names (`get...()` vs record accessors) match the existing codebase seamlessly.

---

### 1. Domain Context (Variant 9: Event & Conference Management)
- `Participant`: `email` (🔑, lowercase), `fullName`, `organization`
- `Venue`: `venueCode` (🔑, e.g. `"HALL-A"`), `name`, `capacity` (`int > 0`)
- `Event`: `eventCode` (🔑), `title`, `venue` (`Venue`), `category` (`TECH`, `SCIENCE`, `BUSINESS`, `ART`), `startDate` (`LocalDate`), `endDate` (`LocalDate >= startDate`)
- `EventRegistration` (🔑❓): `event` (`Event`), `participant` (`Participant`), `ticketType` (`STANDARD`, `VIP`, `SPEAKER`, `PRESS`), `registrationDate` (`LocalDate <= event.getStartDate()`)

---

### 2. Part 1 — Repositories & Ordering

1. **Natural Order (`Comparable<T>`)**:
   - Implement `Comparable<Event>` on `Event` and `Comparable<Venue>` on `Venue` based on their primary identity fields (`eventCode` and `venueCode` respectively).
   - Use `String::compareTo` / `Comparator.comparing(...)`. Never use subtraction (`a - b`).
   - Ensure `compareTo` is consistent with `equals`: `a.compareTo(b) == 0` if and only if `a.equals(b)`.

2. **Enhance `GenericRepository<T>`**:
   - Keep all fields in `GenericRepository<T>` strictly `private`. Subclasses must access data only via public methods.
   - Create `public enum SortOrder { ASC, DESC }` in the same package as `GenericRepository<T>`.
   - Add two sorting methods using **Stream API** (no `for` loops, no string flags like `"asc"`):
     - `public List<T> findAllSorted(Comparator<T> comparator)`
     - `public List<T> findAllSortedByIdentity(SortOrder order)` (sorts by the repository's identity keys in `ASC` or `DESC` order).
   - Add `public Stream<T> stream()` returning a stream over the repository elements.

3. **Domain Repositories (`EventRepository` & `VenueRepository`)**:
   - Create `EventRepository extends GenericRepository<Event>` and `VenueRepository extends GenericRepository<Venue>`.
   - Pass the identity extractor via a **method reference** in `super(...)` (e.g., `Event::getEventCode` or `Event::eventCode` matching the existing accessor), NOT a lambda.
   - Implement at least **two domain sorting methods** in each repository that delegate to inherited `findAllSorted(...)` using lambdas and method references:
     - In `EventRepository`:
       1. `findAllSortedByStartDate()` (ascending by `startDate`, then `eventCode`).
       2. `findAllSortedByCategoryAndStartDateDesc()` (multi-level comparator using `Comparator.comparing(...)`, `.thenComparing(...)`, `.reversed()`, and `Comparator.nullsLast(...)` where appropriate).
     - In `VenueRepository`:
       1. `findAllSortedByCapacityDesc()` (using `Integer.compare` / `Comparator.comparingInt(...).reversed()`).
       2. `findAllSortedByNameAndCapacity()` (multi-level comparator using `thenComparing` and `nullsLast`).

4. **Collection with Custom Comparator (`TreeSet` / `TreeMap`)**:
   - Create a `TreeSet<Venue>` initialized with a custom comparator that is **not** consistent with `equals` (e.g., `Comparator.comparingInt(Venue::getCapacity)`).
   - Add two distinct `Venue` objects (different `venueCode`, so `equals()` returns `false`) that have the exact same `capacity`.
   - Demonstrate that the resulting `TreeSet` has size `1`.

---

### 3. Part 2 — Search, Grouping & Aggregation via Stream API

**STRICT CONSTRAINT:** Do NOT use `for` loops in any sorting, searching, grouping, or aggregation method. Use Stream API exclusively (`filter`, `map`, `sorted`, `distinct`, `limit`).

1. **Search Methods in Domain Repositories**:
   - In `EventRepository`:
     - Text match (exact/partial, case-insensitive): `findByTitleContaining(String keyword)`
     - Date range (inclusive): `findByStartDateBetween(LocalDate from, LocalDate to)`
     - Two conditions simultaneously: `findByCategoryAndStartDateAfter(String category, LocalDate date)`
     - Distinct/mapped stream operation: `findDistinctCategories()` (using `map`, `distinct`, `sorted`)
   - In `VenueRepository`:
     - Text match (exact/partial, case-insensitive): `findByNameContaining(String keyword)`
     - Numeric range (inclusive): `findByCapacityBetween(int minCapacity, int maxCapacity)`
     - Two conditions simultaneously: `findByNameContainingAndMinCapacity(String keyword, int minCapacity)`
     - Top-N sorted stream operation: `findTopLargestVenues(int limit)` (using `sorted` and `limit`)

2. **Single-Object Search (`Optional<T>`)**:
   - Add methods returning `Optional<T>` using `.findFirst()` (e.g., `findFirstByCategory(String category)` in `EventRepository` and `findFirstByMinCapacity(int minCapacity)` in `VenueRepository`).

3. **Grouping & Aggregation (3 distinct return types across repositories)**:
   - Grouping by field (`Collectors.groupingBy`):
     `public Map<String, List<Event>> groupByCategory()` in `EventRepository`.
   - Counting/averaging/summing by group (`Collectors.groupingBy` + downstream collector):
     `public Map<String, Long> countEventsByCategory()` (using `Collectors.counting()`) and/or `public Map<String, Double> averageCapacityByNamePrefix()` in `VenueRepository`.
   - Reducing entire collection to a single number (`reduce` or `mapToInt().sum()` / `summaryStatistics()`):
     `public int getTotalCapacity()` in `VenueRepository` (using `map(Venue::getCapacity).reduce(0, Integer::sum)` so an empty repository safely returns `0`).

---

### 4. Part 3 — Logging, JUnit 5 Tests & Main

1. **SLF4J Logging (3 levels: `INFO`, `WARN`, `ERROR`)**:
   - Log every sort operation (criterion + number of returned elements) at `INFO`.
   - Log every search operation (criterion + number of matches found) at `INFO`, and log empty search results at `WARN`.
   - Log exceptions / invalid operations (such as reusing a consumed stream or invalid arguments) at `ERROR`.

2. **JUnit 5 Tests (Minimum 10 tests)**:
   Write comprehensive JUnit 5 tests with English `@DisplayName` annotations covering:
   1. Natural order: `Collections.sort(...)` on `List<Event>` and `List<Venue>` produces the expected order.
   2. Multi-level comparator: objects with equal primary key are ordered by the secondary key.
   3. `findAllSortedByIdentity(SortOrder.ASC)` and `findAllSortedByIdentity(SortOrder.DESC)` return mutually reversed lists.
   4. Comparator precision/safety: sorting objects with close numeric/comparable values (e.g., difference of 1 or fractional averages) works accurately without overflow or truncation.
   5. `TreeSet` with comparator inconsistent with `equals`: adding two distinct objects with equal comparator keys results in `size() == 1`.
   6. Search methods: range search excludes boundary-violating values; two-condition search excludes objects matching only one condition; text search matches properly.
   7. Single-object search (`findFirst...`) returns `Optional.empty()` when no match exists.
   8. `groupingBy` (`groupByCategory`) returns the expected number of groups and expected group size.
   9. Aggregation (`getTotalCapacity`) on an empty repository does not throw and returns `0`.
   10. Reusing an already consumed `Stream<T>` from `repository.stream()` throws `IllegalStateException`.

3. **Update `Main`**:
   Demonstrate all 9 required scenarios with **Ukrainian** console output:
   1. Populate `EventRepository` and `VenueRepository` with realistic conference data.
   2. Sort using natural order (`Comparable`) and domain criteria (including multi-level sorting).
   3. Call `findAllSortedByIdentity` with both `SortOrder.ASC` and `SortOrder.DESC`.
   4. Demonstrate `TreeSet<Venue>` with custom capacity comparator on two distinct venues with identical capacity.
   5. Execute searches for every implemented criterion (text, range, two conditions, `distinct`/`limit`).
   6. Demonstrate missing search result handling using `Optional` methods (`orElse`, `orElseGet`, `map`, `ifPresent`, `orElseThrow`) — **NEVER** use `isPresent() + get()`.
   7. Demonstrate grouping (`groupByCategory`, `countEventsByCategory`) and aggregation (`getTotalCapacity`).
   8. Demonstrate single-use `Stream<T>`: consume `repository.stream()` once, attempt to consume it a second time, catch `IllegalStateException`, and log it cleanly without crashing.
   9. Show SLF4J logging across `INFO`, `WARN`, and `ERROR`.

4. **Update `README.md` (for branch `lab5`)**:
   - Add a clear 3–4 sentence explanation (in Ukrainian) of the `TreeSet` comparator experiment (why two distinct objects resulted in 1 element in the set).
   - Add a placeholder section `## 🤖 Частина про AI` (5–7 sentences in Ukrainian) summarizing the prompt used and what to verify/refine manually.

---

### 5. Code Quality & Language Rules
- **English ONLY** for all code, class/method names, comments, Javadoc, `@DisplayName`, and exception messages.
- **Ukrainian ONLY** for user-facing console output in `Main` and `README.md` explanations.
- **Zero raw types** (no unparameterized `GenericRepository`, `List`, `Map`, `Comparator`, etc.).
- **Zero `for` loops** in sorting and searching methods.

# Лабораторна робота №5 — варіант 9
## Comparable, Comparator та Stream API

У роботі реалізовано природне сортування подій за кодом події та майданчиків за кодом майданчика. Репозиторії надають сортування за доменними критеріями, потоковий пошук, групування, підрахунок і обчислення загальної та середньої місткості. Методи пошуку повертають списки або `Optional`, а операції репозиторіїв журналюються через SLF4J.

### Експеримент із `TreeSet`

Для експерименту `TreeSet` використовує компаратор, який порівнює майданчики лише за місткістю. Два майданчики мають різні коди, тому це різні об’єкти за `equals`. Однак компаратор повертає нуль для однакової місткості, а `TreeSet` трактує такі елементи як дублікати. Тому після додавання двох майданчиків у множині залишається один елемент.

## AI

Для цієї роботи AI отримав завдання реалізувати Лабораторну роботу №5 для варіанта 9 — «Управління подіями та конференціями». У промпті було визначено моделі, природний порядок, сортування, пошук, групування, агрегацію, журналювання, JUnit 5 і демонстрацію в `Main`. Також окремо вимагалося використовувати Stream API, не застосовувати цикли у пошукових та агрегувальних методах і зберігати сумісність із наявними accessors. Вручну слід перевірити, що порядок сортування відповідає очікуванням і `compareTo` узгоджений з `equals`. Варто запустити всі тести й переглянути поведінку пошуку на межах діапазонів, порожніх репозиторіях і некоректних аргументах. Перевірте повідомлення журналу рівнів `INFO`, `WARN` та `ERROR` і переконайтеся, що консольний вивід `Main` українською. За потреби уточніть тексти прикладів і дані відповідно до фактичної умови та результатів власного запуску.