package ua.kpi.comsys.vthreads;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * Behaviour every aggregator must have, regardless of the threading model.
 */
@Timeout(10)
abstract class AggregatorContractTest {

    static final SearchQuery QUERY = new SearchQuery("KBP", "JFK", LocalDate.now().plusDays(30));

    private AutoCloseable created;

    abstract FlightHotelAggregator create(List<TravelProvider> providers);

    FlightHotelAggregator aggregator(TravelProvider... providers) {
        FlightHotelAggregator aggregator = create(List.of(providers));
        if (aggregator instanceof AutoCloseable closeable) {
            created = closeable;
        }
        return aggregator;
    }

    @AfterEach
    void closeAggregator() throws Exception {
        if (created != null) {
            created.close();
        }
    }

    @Test
    void mergesOffersFromAllProviders() {
        AggregatedResult result = aggregator(
                StubProvider.ok("SkyScanner", 10, 2),
                StubProvider.ok("Booking", 10, 1),
                StubProvider.ok("Expedia", 10, 3)).aggregateOffers(QUERY);

        Map<String, Long> perProvider = result.offers().stream()
                .collect(Collectors.groupingBy(TravelOffer::providerName, Collectors.counting()));
        assertEquals(Map.of("SkyScanner", 2L, "Booking", 1L, "Expedia", 3L), perProvider);
    }

    @Test
    void ignoresFailedProvider() {
        AggregatedResult result = aggregator(
                StubProvider.ok("SkyScanner", 10, 2),
                StubProvider.failing("Booking", 10),
                StubProvider.ok("Expedia", 10, 1)).aggregateOffers(QUERY);

        assertEquals(3, result.offers().size());
        assertTrue(result.offers().stream().noneMatch(o -> o.providerName().equals("Booking")));
    }

    @Test
    void returnsEmptyOffersWhenAllProvidersFail() {
        AggregatedResult result = aggregator(
                StubProvider.failing("SkyScanner", 5),
                StubProvider.failing("Booking", 5),
                StubProvider.failing("Expedia", 5)).aggregateOffers(QUERY);

        assertTrue(result.offers().isEmpty());
        assertEquals(QUERY, result.query());
    }

    @Test
    void buildsResultWithTraceIdAndQuery() {
        FlightHotelAggregator aggregator = aggregator(StubProvider.ok("SkyScanner", 0, 1));

        AggregatedResult first = aggregator.aggregateOffers(QUERY);
        AggregatedResult second = aggregator.aggregateOffers(QUERY);

        assertTrue(first.traceId().matches(
                "TRACE-FLIGHT-[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"), first.traceId());
        assertNotEquals(first.traceId(), second.traceId());
        assertEquals(QUERY, first.query());
    }

    @Test
    void offersListIsImmutable() {
        AggregatedResult result = aggregator(StubProvider.ok("SkyScanner", 0, 1)).aggregateOffers(QUERY);

        assertThrows(UnsupportedOperationException.class, () -> result.offers().clear());
    }

    @Test
    void callsProvidersInParallel() {
        StubProvider[] providers = {
                StubProvider.ok("SkyScanner", 300, 1),
                StubProvider.ok("Booking", 300, 1),
                StubProvider.ok("Expedia", 300, 1)};

        AggregatedResult result = aggregator(providers).aggregateOffers(QUERY);

        assertTrue(result.executionTimeMs() >= 300, "time: " + result.executionTimeMs());
        assertTrue(result.executionTimeMs() < 800, "providers ran sequentially: " + result.executionTimeMs());
        for (StubProvider provider : providers) {
            assertEquals(1, provider.calls.get());
        }
    }

    @Test
    void rejectsInvalidQueryWithoutCallingProviders() {
        StubProvider provider = StubProvider.ok("SkyScanner", 0, 1);
        FlightHotelAggregator aggregator = aggregator(provider);

        assertThrows(IllegalArgumentException.class, () -> aggregator.aggregateOffers(null));
        assertThrows(IllegalArgumentException.class,
                () -> aggregator.aggregateOffers(new SearchQuery("kbp", "JFK", QUERY.date())));
        assertThrows(IllegalArgumentException.class,
                () -> aggregator.aggregateOffers(new SearchQuery("KBP", "KBP", QUERY.date())));
        assertThrows(IllegalArgumentException.class,
                () -> aggregator.aggregateOffers(new SearchQuery("KBP", "JFK", LocalDate.now().minusDays(1))));
        assertEquals(0, provider.calls.get());
    }

    @Test
    void rejectsMissingProviders() {
        assertThrows(IllegalArgumentException.class, () -> create(List.of()));
        assertThrows(IllegalArgumentException.class, () -> create(null));
    }

    static List<Thread> threadsOf(StubProvider... providers) {
        return Arrays.stream(providers)
                .flatMap(p -> p.threads.stream())
                .collect(Collectors.toList());
    }
}
