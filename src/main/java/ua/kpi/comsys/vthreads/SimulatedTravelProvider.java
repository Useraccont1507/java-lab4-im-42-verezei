package ua.kpi.comsys.vthreads;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;

/**
 * Imitates a remote provider: blocking sleep for a random delay, then either
 * fails with "Provider timeout" or returns 1-3 random offers.
 */
public class SimulatedTravelProvider implements TravelProvider {

    public static final long MIN_DELAY_MS = 200;
    public static final long MAX_DELAY_MS = 800;
    public static final double FAILURE_PROBABILITY = 0.15;

    static final BigDecimal MIN_PRICE = new BigDecimal("50.00");
    static final BigDecimal MAX_PRICE = new BigDecimal("2500.00");
    static final double MIN_RATING = 1.0;
    static final double MAX_RATING = 5.0;

    private final String name;
    private final long minDelayMs;
    private final long maxDelayMs;
    private final double failureProbability;
    private final Supplier<RandomGenerator> random;

    public SimulatedTravelProvider(String name) {
        this(name, MIN_DELAY_MS, MAX_DELAY_MS, FAILURE_PROBABILITY, ThreadLocalRandom::current);
    }

    public SimulatedTravelProvider(String name, long minDelayMs, long maxDelayMs,
                                   double failureProbability, Supplier<RandomGenerator> random) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Provider name cannot be blank");
        }
        if (minDelayMs < 0 || maxDelayMs < minDelayMs) {
            throw new IllegalArgumentException("Invalid delay range: " + minDelayMs + ".." + maxDelayMs);
        }
        if (failureProbability < 0 || failureProbability > 1) {
            throw new IllegalArgumentException("Failure probability must be in [0, 1]");
        }
        this.name = name;
        this.minDelayMs = minDelayMs;
        this.maxDelayMs = maxDelayMs;
        this.failureProbability = failureProbability;
        this.random = random;
    }

    public static List<TravelProvider> defaults() {
        return List.of(
                new SimulatedTravelProvider("SkyScanner"),
                new SimulatedTravelProvider("Booking"),
                new SimulatedTravelProvider("Expedia"));
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public List<TravelOffer> search(SearchQuery query) {
        RandomGenerator rnd = random.get();
        sleep(rnd.nextLong(minDelayMs, maxDelayMs + 1));
        if (rnd.nextDouble() < failureProbability) {
            throw new RuntimeException("Provider timeout");
        }
        int count = rnd.nextInt(1, 4);
        List<TravelOffer> offers = new ArrayList<>(count);
        for (int i = 1; i <= count; i++) {
            offers.add(new TravelOffer(name, randomPrice(rnd), randomRating(rnd),
                    "%s %s -> %s on %s, option %d".formatted(
                            name, query.origin(), query.destination(), query.date(), i)));
        }
        return offers;
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Provider interrupted", e);
        }
    }

    private static BigDecimal randomPrice(RandomGenerator rnd) {
        long cents = rnd.nextLong(MIN_PRICE.movePointRight(2).longValue(),
                MAX_PRICE.movePointRight(2).longValue() + 1);
        return BigDecimal.valueOf(cents, 2);
    }

    private static double randomRating(RandomGenerator rnd) {
        int tenths = rnd.nextInt((int) (MIN_RATING * 10), (int) (MAX_RATING * 10) + 1);
        return tenths / 10.0;
    }
}
