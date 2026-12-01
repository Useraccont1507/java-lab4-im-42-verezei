package ua.kpi.comsys.vthreads;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

class VirtualThreadFlightHotelAggregatorTest extends AggregatorContractTest {

    @Override
    FlightHotelAggregator create(List<TravelProvider> providers) {
        return new VirtualThreadFlightHotelAggregator(providers);
    }

    @Test
    void runsEveryProviderOnItsOwnVirtualThread() {
        StubProvider a = StubProvider.ok("A", 10, 1);
        StubProvider b = StubProvider.ok("B", 10, 1);
        StubProvider c = StubProvider.ok("C", 10, 1);

        aggregator(a, b, c).aggregateOffers(QUERY);

        List<Thread> threads = threadsOf(a, b, c);
        assertEquals(3, threads.stream().distinct().count());
        assertTrue(threads.stream().allMatch(Thread::isVirtual));
    }

    @Test
    void providerThreadsAreFinishedWhenCallReturns() {
        StubProvider a = StubProvider.ok("A", 50, 1);
        StubProvider b = StubProvider.failing("B", 20);

        aggregator(a, b).aggregateOffers(QUERY);

        assertTrue(threadsOf(a, b).stream().noneMatch(Thread::isAlive));
    }

    @Test
    @Timeout(15)
    void handlesTenThousandConcurrentRequests() {
        FlightHotelAggregator aggregator = aggregator(
                StubProvider.ok("SkyScanner", 200, 1),
                StubProvider.ok("Booking", 200, 1),
                StubProvider.ok("Expedia", 200, 1));

        long start = System.nanoTime();
        List<AggregatedResult> results;
        try (ExecutorService clients = Executors.newVirtualThreadPerTaskExecutor()) {
            List<CompletableFuture<AggregatedResult>> futures = IntStream.range(0, 10_000)
                    .mapToObj(_ -> CompletableFuture.supplyAsync(() -> aggregator.aggregateOffers(QUERY), clients))
                    .toList();
            results = futures.stream().map(CompletableFuture::join).toList();
        }
        long elapsedMs = (System.nanoTime() - start) / 1_000_000;

        assertEquals(10_000, results.size());
        assertTrue(results.stream().allMatch(r -> r.offers().size() == 3));
        assertTrue(elapsedMs < 10_000, "elapsed: " + elapsedMs);
    }

    @Test
    void interruptedCallerCancelsProviders() throws InterruptedException {
        StubProvider slow = StubProvider.ok("Slow", 5_000, 1);

        InterruptibleAggregatorTests.assertCallerInterruptCancelsProviders(aggregator(slow), slow);
    }
}
