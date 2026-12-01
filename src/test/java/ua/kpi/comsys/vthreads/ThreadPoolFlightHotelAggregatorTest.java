package ua.kpi.comsys.vthreads;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class ThreadPoolFlightHotelAggregatorTest extends AggregatorContractTest {

    @Override
    FlightHotelAggregator create(List<TravelProvider> providers) {
        return new ThreadPoolFlightHotelAggregator(providers, ThreadPoolFlightHotelAggregator.DEFAULT_POOL_SIZE);
    }

    @Test
    void runsProvidersOnPooledPlatformThreads() {
        StubProvider a = StubProvider.ok("A", 10, 1);
        StubProvider b = StubProvider.ok("B", 10, 1);

        aggregator(a, b).aggregateOffers(QUERY);

        for (Thread thread : threadsOf(a, b)) {
            assertFalse(thread.isVirtual());
            assertTrue(thread.getName().startsWith("tp-provider-"), thread.getName());
        }
    }

    @Test
    void singleThreadPoolRunsProvidersOneByOne() {
        try (var aggregator = new ThreadPoolFlightHotelAggregator(List.of(
                StubProvider.ok("A", 150, 1),
                StubProvider.ok("B", 150, 1),
                StubProvider.ok("C", 150, 1)), 1)) {

            long timeMs = aggregator.aggregateOffers(QUERY).executionTimeMs();

            assertTrue(timeMs >= 450, "time: " + timeMs);
        }
    }

    @Test
    void rejectsNonPositivePoolSize() {
        List<TravelProvider> providers = List.of(StubProvider.ok("A", 0, 1));

        assertThrows(IllegalArgumentException.class, () -> new ThreadPoolFlightHotelAggregator(providers, 0));
    }

    @Test
    void rejectsNullValidator() {
        List<TravelProvider> providers = List.of(StubProvider.ok("A", 0, 1));

        assertThrows(IllegalArgumentException.class,
                () -> new ThreadPoolFlightHotelAggregator(providers, 1, null));
    }

    @Test
    void interruptedCallerCancelsProviders() throws InterruptedException {
        StubProvider slow = StubProvider.ok("Slow", 5_000, 1);

        InterruptibleAggregatorTests.assertCallerInterruptCancelsProviders(aggregator(slow), slow);
    }
}
