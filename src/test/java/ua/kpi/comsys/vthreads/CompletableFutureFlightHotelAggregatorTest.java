package ua.kpi.comsys.vthreads;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import org.junit.jupiter.api.Test;

class CompletableFutureFlightHotelAggregatorTest extends AggregatorContractTest {

    @Override
    FlightHotelAggregator create(List<TravelProvider> providers) {
        return new CompletableFutureFlightHotelAggregator(providers, 10);
    }

    private CompletableFutureFlightHotelAggregator async(TravelProvider... providers) {
        return (CompletableFutureFlightHotelAggregator) aggregator(providers);
    }

    @Test
    void asyncCallReturnsBeforeProvidersFinish() {
        CompletableFuture<AggregatedResult> future = async(
                StubProvider.ok("A", 200, 1),
                StubProvider.ok("B", 200, 2)).aggregateOffersAsync(QUERY);

        assertFalse(future.isDone());
        assertEquals(3, future.join().offers().size());
    }

    @Test
    void asyncCallValidatesImmediately() {
        CompletableFutureFlightHotelAggregator aggregator = async(StubProvider.ok("A", 0, 1));

        assertThrows(IllegalArgumentException.class, () -> aggregator.aggregateOffersAsync(null));
    }

    @Test
    void failedStageDoesNotFailWholeChain() {
        AggregatedResult result = async(
                StubProvider.failing("A", 50),
                StubProvider.ok("B", 10, 2)).aggregateOffersAsync(QUERY).join();

        assertEquals(2, result.offers().size());
    }

    @Test
    void runsProvidersOnOwnPlatformThreads() {
        StubProvider a = StubProvider.ok("A", 10, 1);

        async(a).aggregateOffersAsync(QUERY).join();

        for (Thread thread : threadsOf(a)) {
            assertFalse(thread.isVirtual());
            assertTrue(thread.getName().startsWith("cf-provider-"), thread.getName());
        }
    }

    @Test
    void rejectsNonPositivePoolSize() {
        List<TravelProvider> providers = List.of(StubProvider.ok("A", 0, 1));

        assertThrows(IllegalArgumentException.class, () -> new CompletableFutureFlightHotelAggregator(providers, 0));
    }
}
