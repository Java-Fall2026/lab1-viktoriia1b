package ua.conference.repository;

import ua.conference.model.Participant;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class SearchBenchmark {
    private static final int ENTITY_COUNT = 100_000;
    private static final int WARMUP_ITERATIONS = 100;
    private static final int MEASUREMENT_ITERATIONS = 100;
    private static final int MEASUREMENT_ROUNDS = 9;
    private static volatile long blackhole;

    private SearchBenchmark() {
    }

    public static void main(String[] args) {
        IdentityExtractor<Participant> extractor = Participant::email;
        GenericRepository<Participant> repository = new GenericRepository<>(Participant.class, extractor);
        List<Participant> participants = new ArrayList<>(ENTITY_COUNT);
        for (int index = 0; index < ENTITY_COUNT; index++) {
            participants.add(new Participant(
                    String.format(Locale.ROOT, "user%06d@example.com", index),
                    "Benchmark User " + index,
                    "Benchmark Organization"));
        }
        repository.addAll(participants);
        List<Participant> snapshot = repository.findAll();

        SearchOperation mapSearch = repository::findByIdentity;
        SearchOperation listSearch = identity -> linearSearch(snapshot, identity, extractor);
        List<Scenario> scenarios = List.of(
                new Scenario("First element", participants.get(0).email()),
                new Scenario("Last element", participants.get(ENTITY_COUNT - 1).email()),
                new Scenario("Missing identity", "missing@example.com"));

        System.out.printf(Locale.ROOT, "Search benchmark: %,d participants%n", ENTITY_COUNT);
        System.out.println("Scenario | Map median (ns/search) | List median (ns/search) | List/Map");
        System.out.println("--- | ---: | ---: | ---:");
        for (Scenario scenario : scenarios) {
            warmUp(mapSearch, scenario.identity());
            warmUp(listSearch, scenario.identity());

            long mapMedian = medianNanosPerSearch(mapSearch, scenario.identity());
            long listMedian = medianNanosPerSearch(listSearch, scenario.identity());
            System.out.printf(Locale.ROOT, "%s | %,d | %,d | %.1fx%n",
                    scenario.name(), mapMedian, listMedian, (double) listMedian / mapMedian);
        }
        System.out.println("Checksum: " + blackhole);
    }

    private static <E> Optional<E> linearSearch(
            List<E> items, String identity, IdentityExtractor<E> extractor) {
        for (E item : items) {
            if (identity.equals(extractor.identityOf(item))) {
                return Optional.of(item);
            }
        }
        return Optional.empty();
    }

    private static void warmUp(SearchOperation operation, String identity) {
        long checksum = 0;
        for (int iteration = 0; iteration < WARMUP_ITERATIONS; iteration++) {
            checksum += resultHash(operation.find(identity));
        }
        blackhole = checksum;
    }

    private static long medianNanosPerSearch(SearchOperation operation, String identity) {
        long[] samples = new long[MEASUREMENT_ROUNDS];
        long checksum = 0;
        for (int round = 0; round < MEASUREMENT_ROUNDS; round++) {
            long startedAt = System.nanoTime();
            for (int iteration = 0; iteration < MEASUREMENT_ITERATIONS; iteration++) {
                checksum += resultHash(operation.find(identity));
            }
            samples[round] = (System.nanoTime() - startedAt) / MEASUREMENT_ITERATIONS;
        }
        blackhole = checksum;
        Arrays.sort(samples);
        return samples[samples.length / 2];
    }

    private static int resultHash(Optional<Participant> result) {
        return result.map(participant -> participant.email().hashCode()).orElse(1);
    }

    private interface SearchOperation {
        Optional<Participant> find(String identity);
    }

    private record Scenario(String name, String identity) {
    }
}
