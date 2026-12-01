package ua.kpi.comsys.vthreads;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;

/**
 * Fires all queries at once and waits for every response.
 * Latency of a request is measured from its submission to its completion,
 * so time spent waiting in a queue is included.
 */
public final class LoadRunner {

    public record Result(int requests, long totalNanos, long[] latenciesNanos, long offers, int failedRequests) {

        public double throughputOpsPerSec() {
            return requests / (totalNanos / 1_000_000_000.0);
        }

        public long totalMillis() {
            return totalNanos / 1_000_000;
        }
    }

    private LoadRunner() {
    }

    public static Result run(List<SearchQuery> queries,
                             Function<SearchQuery, CompletableFuture<AggregatedResult>> submit) {
        int n = queries.size();
        long[] latencies = new long[n];
        AtomicLong offers = new AtomicLong();
        AtomicInteger failed = new AtomicInteger();
        CompletableFuture<?>[] requests = new CompletableFuture<?>[n];

        long start = System.nanoTime();
        for (int i = 0; i < n; i++) {
            int index = i;
            long submittedAt = System.nanoTime();
            requests[i] = submit.apply(queries.get(i)).handle((result, error) -> {
                latencies[index] = System.nanoTime() - submittedAt;
                if (error == null) {
                    offers.addAndGet(result.offers().size());
                } else {
                    failed.incrementAndGet();
                }
                return null;
            });
        }
        CompletableFuture.allOf(requests).join();
        long total = System.nanoTime() - start;

        return new Result(n, total, latencies, offers.get(), failed.get());
    }
}
