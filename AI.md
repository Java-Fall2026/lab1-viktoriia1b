# Task Context & Prompt for Java Lab 4 Implementation (Variant 9: Event & Conference Management)

## 1. Task Context & Environment
- **Branch Context:** You are currently checked out on the `lab4` branch in an existing Java project built on top of Labs 1–3.
- **Goal:** Implement Generics, Collections, a generic repository (`GenericRepository<T>`), a functional interface (`IdentityExtractor<T>`), logging, and JUnit 5 unit tests for **Variant 9: Event & Conference Management**.
- **Package Namespace:** `ua.conference`
- **Scope:** Modify and add code files only; do not alter git branches or repository structure outside `src/`.

---

## 2. Domain Entities & Unique Identity Keys (Variant 9)
Reuse all existing domain records, classes, and enums from previous labs (`ua.conference.model`):
1. **`Participant`** (record) — unique identity key: `email` (String, lowercased)
2. **`Venue`** (record) — unique identity key: `venueCode` (String, e.g., `"HALL-A"`)
3. **`Event`** (class) — unique identity key: `eventCode` (String)
4. **`EventRegistration`** (class/record) — unique identity key: composite or natural key (e.g., `event.getEventCode() + ":" + participant.email()`)
5. **Enums:** `Category` (`TECH`, `SCIENCE`, `BUSINESS`, `ART`), `TicketType` (`STANDARD`, `VIP`, `SPEAKER`, `PRESS`)

---

## 3. Technical Requirements & Implementation Details

### 1. Functional Interface `IdentityExtractor<T>` (`ua.conference.repository`)
- Create a `@FunctionalInterface` named `IdentityExtractor<T>`:
  ```java
  package ua.conference.repository;

  @FunctionalInterface
  public interface IdentityExtractor<T> {
      String extract(T entity);
  }
  
  (Note: Parameterizing the key type as IdentityExtractor<T, K> or returning String / Object is acceptable—choose a clean, consistent signature such as IdentityExtractor<T, ID> or IdentityExtractor<T> returning String so all Variant 9 keys work seamlessly).

### 2. Generic Repository GenericRepository<T> (ua.conference.repository)
Create a parameterized repository class public class GenericRepository<T>:

Accept an IdentityExtractor<T> in its constructor (validate non-null).

Store elements using appropriate Java Collections (e.g., Map<String, T> or List<T> backed by identity checks) to enforce uniqueness by extracted identity.

Required Methods:

boolean add(T item) (or void add(T item)): Adds an item if its identity does not already exist; handle/prevent duplicate identities cleanly (e.g., return false or log a WARN when a duplicate identity is detected, without corrupting existing data).

boolean remove(T item) and/or boolean removeByIdentity(String identity): Removes the matching element and logs the operation.

List<T> getAll(): Returns an unmodifiable copy/snapshot (List.copyOf(...)) of all stored elements.

Optional<T> findByIdentity(String identity): Searches for and returns an Optional<T> matching the unique identity key (return Optional.empty() if null/blank or not found).

int size() / boolean containsIdentity(String identity) (helpful utility methods).

### 3. Logging (SLF4J)
Add an SLF4J Logger (LoggerFactory.getLogger(GenericRepository.class)) inside GenericRepository<T>.

Log key repository lifecycle operations using parameterized messages ({}):

INFO: Successful addition of an entity (including its identity), removal of an entity.

WARN: Attempt to add a duplicate entity with an already registered identity (or invalid/null input).

DEBUG / INFO: Identity lookup (findByIdentity) results when helpful.

### 4. Unit Tests with JUnit 5 (src/test/java/ua/conference/repository)
Write comprehensive JUnit 5 tests (with @Test and English @DisplayName annotations) verifying:

Adding and retrieving elements across multiple entity types (Participant, Venue, Event, EventRegistration) using lambda/method-reference IdentityExtractor instances.

Searching existing and non-existing elements via findByIdentity(...) (Optional present vs empty).

Duplicate identity handling (verifying duplicates are rejected/not duplicated and repository size remains consistent).

Removing elements (remove / removeByIdentity) and verifying getAll() immutability/contents.

### 5. Application Entry Point (Main.java)
Update ua.conference.Main to demonstrate all required scenarios:

Instantiate GenericRepository instances for multiple domain types (Participant, Venue, Event, EventRegistration) using lambda expressions or method references for IdentityExtractor.

Add valid domain objects of different types into their respective repositories.

Perform findByIdentity(...) lookups (both successful hits and missing keys) and display results.

Demonstrate duplicate data handling (attempting to add objects with duplicate email, venueCode, or eventCode) and show the resulting repository state and logs.

Demonstrate element removal and listing all stored items.

### 4. Language & Formatting Standards
English Only: All Javadoc comments, inline comments, @DisplayName test descriptions, and exception messages must be written in English.

Ukrainian for Console Output: User-facing console output strings in Main.java must be in Ukrainian.

### 5. Verification Step
Ensure all code compiles cleanly and all unit tests pass:

Execute ./gradlew test

Execute ./gradlew run

Please apply all required additions and modifications directly to the codebase on the lab4 branch.
