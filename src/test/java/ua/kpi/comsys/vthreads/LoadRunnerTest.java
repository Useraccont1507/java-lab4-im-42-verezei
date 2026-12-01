package ua.kpi.comsys.vthreads;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

class LoadRunnerTest {

    private static final List<SearchQuery> QUERIES = SearchQueries.random(100, 1, LocalDate.now());

    @Test
    void countsOffersFailuresAndLatencies() {
        AtomicInteger counter = new AtomicInteger();

        LoadRunner.Result result = LoadRunner.run(QUERIES, query -> {
            if (counter.incrementAndGet() % 10 == 0) {
                return CompletableFuture.failedFuture(new RuntimeException("boom"));
            }
            return CompletableFuture.completedFuture(new AggregatedResult("t", query,
                    List.of(new TravelOffer("A", BigDecimal.TEN, 3.0, "")), 0));
        });

        assertEquals(100, result.requests());
        assertEquals(10, result.failedRequests());
        assertEquals(90, result.offers());
        assertEquals(100, result.latenciesNanos().length);
        assertTrue(result.throughputOpsPerSec() > 0);
    }

    @Test
    void requestsRunConcurrently() {
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            LoadRunner.Result result = LoadRunner.run(QUERIES, query -> CompletableFuture.supplyAsync(() -> {
                sleep(100);
                return new AggregatedResult("t", query, List.of(), 100);
            }, executor));

            assertTrue(result.totalMillis() < 1_000, "total: " + result.totalMillis());
            for (long latency : result.latenciesNanos()) {
                assertTrue(latency >= 100_000_000L);
            }
        }
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
