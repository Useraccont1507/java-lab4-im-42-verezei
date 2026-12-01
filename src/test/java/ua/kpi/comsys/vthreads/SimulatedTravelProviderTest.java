package ua.kpi.comsys.vthreads;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;

import org.junit.jupiter.api.Test;

class SimulatedTravelProviderTest {

    private static final SearchQuery QUERY = new SearchQuery("KBP", "CDG", LocalDate.now().plusDays(7));

    private static SimulatedTravelProvider instant(double failureProbability) {
        return new SimulatedTravelProvider("Test", 0, 0, failureProbability, ThreadLocalRandom::current);
    }

    @Test
    void returnsOffersWithinAllowedRanges() {
        SimulatedTravelProvider provider = instant(0);

        for (int i = 0; i < 1_000; i++) {
            List<TravelOffer> offers = provider.search(QUERY);

            assertTrue(offers.size() >= 1 && offers.size() <= 3);
            for (TravelOffer offer : offers) {
                assertEquals("Test", offer.providerName());
                assertTrue(offer.price().compareTo(SimulatedTravelProvider.MIN_PRICE) >= 0);
                assertTrue(offer.price().compareTo(SimulatedTravelProvider.MAX_PRICE) <= 0);
                assertEquals(2, offer.price().scale());
                assertTrue(offer.rating() >= 1.0 && offer.rating() <= 5.0);
                assertTrue(offer.details().contains("KBP -> CDG"));
            }
        }
    }

    @Test
    void alwaysFailsWithProbabilityOne() {
        RuntimeException e = assertThrows(RuntimeException.class, () -> instant(1).search(QUERY));

        assertEquals("Provider timeout", e.getMessage());
    }

    @Test
    void failureRateIsCloseToConfigured() {
        Random seeded = new Random(7);
        SimulatedTravelProvider shared = new SimulatedTravelProvider("Test", 0, 0, 0.15, () -> seeded);

        int failures = 0;
        for (int i = 0; i < 10_000; i++) {
            try {
                shared.search(QUERY);
            } catch (RuntimeException e) {
                failures++;
            }
        }

        assertTrue(failures > 1_300 && failures < 1_700, "failures: " + failures);
    }

    @Test
    void sameSeedGivesSameOffers() {
        SimulatedTravelProvider provider = new SimulatedTravelProvider("Test", 0, 0, 0, () -> new Random(7));

        assertEquals(provider.search(QUERY), provider.search(QUERY));
    }

    @Test
    void blocksForAtLeastMinDelay() {
        SimulatedTravelProvider provider =
                new SimulatedTravelProvider("Slow", 100, 120, 0, ThreadLocalRandom::current);

        long start = System.nanoTime();
        provider.search(QUERY);
        long elapsedMs = (System.nanoTime() - start) / 1_000_000;

        assertTrue(elapsedMs >= 100, "elapsed: " + elapsedMs);
    }

    @Test
    void interruptedSleepRestoresFlag() {
        SimulatedTravelProvider provider =
                new SimulatedTravelProvider("Slow", 1_000, 1_000, 0, ThreadLocalRandom::current);

        Thread.currentThread().interrupt();
        RuntimeException e = assertThrows(RuntimeException.class, () -> provider.search(QUERY));

        assertEquals("Provider interrupted", e.getMessage());
        assertTrue(Thread.interrupted());
    }

    @Test
    void defaultsAreThreeKnownProviders() {
        List<String> names = SimulatedTravelProvider.defaults().stream().map(TravelProvider::name).toList();

        assertEquals(List.of("SkyScanner", "Booking", "Expedia"), names);
    }

    @Test
    void rejectsInvalidConfiguration() {
        assertThrows(IllegalArgumentException.class, () -> new SimulatedTravelProvider(" "));
        assertThrows(IllegalArgumentException.class, () -> new SimulatedTravelProvider(null));
        assertThrows(IllegalArgumentException.class,
                () -> new SimulatedTravelProvider("A", -1, 10, 0, ThreadLocalRandom::current));
        assertThrows(IllegalArgumentException.class,
                () -> new SimulatedTravelProvider("A", 10, 5, 0, ThreadLocalRandom::current));
        assertThrows(IllegalArgumentException.class,
                () -> new SimulatedTravelProvider("A", 0, 0, -0.1, ThreadLocalRandom::current));
        assertThrows(IllegalArgumentException.class,
                () -> new SimulatedTravelProvider("A", 0, 0, 1.1, ThreadLocalRandom::current));
        assertFalse(new SimulatedTravelProvider("A").name().isBlank());
    }
}
