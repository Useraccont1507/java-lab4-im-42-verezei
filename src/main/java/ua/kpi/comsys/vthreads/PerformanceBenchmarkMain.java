package ua.kpi.comsys.vthreads;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;

/**
 * Load test of the three aggregators: warm-up, then N parallel requests each.
 * <p>
 * Arguments (optional): {@code requests=10000 warmup=1000 pool=200}
 */
public class PerformanceBenchmarkMain {

    private static final ThreadMXBean THREADS = ManagementFactory.getThreadMXBean();

    record Metrics(String approach, LoadRunner.Result load, LatencyStats latency,
                   int peakPlatformThreads, long heapUsedMb, long heapPeakMb) {
    }

    /** One approach under test: how a request is sent and what to release afterwards. */
    record Scenario(String name, Function<SearchQuery, CompletableFuture<AggregatedResult>> submit,
                    AutoCloseable resources) {
    }

    public static void main(String[] args) throws Exception {
        int requests = intArg(args, "requests", 10_000);
        int warmup = intArg(args, "warmup", 1_000);
        int pool = intArg(args, "pool", 200);

        LocalDate today = LocalDate.now();
        List<SearchQuery> warmupQueries = SearchQueries.random(warmup, 1, today);
        List<SearchQuery> queries = SearchQueries.random(requests, 42, today);

        System.out.printf("Requests: %d, warm-up: %d, platform pool size: %d, CPUs: %d%n%n",
                requests, warmup, pool, Runtime.getRuntime().availableProcessors());

        List<Metrics> results = new ArrayList<>();
        results.add(measure(threadPoolScenario(pool), warmupQueries, queries));
        results.add(measure(completableFutureScenario(pool), warmupQueries, queries));
        results.add(measure(virtualThreadScenario(), warmupQueries, queries));

        printReport(results);
    }

    static Scenario threadPoolScenario(int pool) {
        var aggregator = new ThreadPoolFlightHotelAggregator(SimulatedTravelProvider.defaults(), pool);
        ExecutorService clients = Executors.newFixedThreadPool(pool, Thread.ofPlatform().name("tp-client-", 0).factory());
        return new Scenario("ThreadPoolExecutor",
                query -> CompletableFuture.supplyAsync(() -> aggregator.aggregateOffers(query), clients),
                () -> {
                    clients.close();
                    aggregator.close();
                });
    }

    static Scenario completableFutureScenario(int pool) {
        var aggregator = new CompletableFutureFlightHotelAggregator(SimulatedTravelProvider.defaults(), pool);
        return new Scenario("CompletableFuture", aggregator::aggregateOffersAsync, aggregator);
    }

    static Scenario virtualThreadScenario() {
        var aggregator = new VirtualThreadFlightHotelAggregator(SimulatedTravelProvider.defaults());
        ExecutorService clients = Executors.newVirtualThreadPerTaskExecutor();
        return new Scenario("Virtual Threads",
                query -> CompletableFuture.supplyAsync(() -> aggregator.aggregateOffers(query), clients),
                clients);
    }

    static Metrics measure(Scenario scenario, List<SearchQuery> warmupQueries, List<SearchQuery> queries)
            throws Exception {
        try (AutoCloseable _ = scenario.resources()) {
            System.out.printf("[%s] warm-up...%n", scenario.name());
            LoadRunner.run(warmupQueries, scenario.submit());

            System.gc();
            THREADS.resetPeakThreadCount();
            AtomicLong heapPeak = new AtomicLong(usedHeapMb());
            ScheduledExecutorService sampler = Executors.newSingleThreadScheduledExecutor(
                    Thread.ofPlatform().daemon().name("heap-sampler").factory());
            sampler.scheduleAtFixedRate(() -> heapPeak.accumulateAndGet(usedHeapMb(), Math::max),
                    0, 20, TimeUnit.MILLISECONDS);

            System.out.printf("[%s] execution...%n", scenario.name());
            LoadRunner.Result load = LoadRunner.run(queries, scenario.submit());

            long heapUsed = usedHeapMb();
            int peakThreads = THREADS.getPeakThreadCount();
            sampler.shutdownNow();

            return new Metrics(scenario.name(), load, LatencyStats.fromNanos(load.latenciesNanos()),
                    peakThreads, heapUsed, Math.max(heapPeak.get(), heapUsed));
        }
    }

    static long usedHeapMb() {
        Runtime runtime = Runtime.getRuntime();
        return (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024);
    }

    static void printReport(List<Metrics> results) {
        String header = "%-20s %10s %12s %9s %9s %9s %13s %10s %10s %8s%n";
        String row = "%-20s %10d %12.1f %9.0f %9.0f %9.0f %13d %10d %10d %8.2f%n";
        System.out.println();
        System.out.printf(Locale.ROOT, header, "Approach", "Total ms", "Ops/sec", "p50 ms", "p95 ms", "p99 ms",
                "Peak threads", "Heap MB", "Peak MB", "Offers");
        for (Metrics m : results) {
            System.out.printf(Locale.ROOT, row, m.approach(), m.load().totalMillis(), m.load().throughputOpsPerSec(),
                    m.latency().p50(), m.latency().p95(), m.latency().p99(),
                    m.peakPlatformThreads(), m.heapUsedMb(), m.heapPeakMb(),
                    (double) m.load().offers() / m.load().requests());
        }
    }

    private static int intArg(String[] args, String name, int defaultValue) {
        for (String arg : args) {
            if (arg.startsWith(name + "=")) {
                return Integer.parseInt(arg.substring(name.length() + 1));
            }
        }
        return defaultValue;
    }
}
