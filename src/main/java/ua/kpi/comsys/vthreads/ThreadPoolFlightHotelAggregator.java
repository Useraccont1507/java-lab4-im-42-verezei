package ua.kpi.comsys.vthreads;

import java.util.List;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * Classic model: provider calls run on a fixed pool of platform (OS) threads.
 * While a provider sleeps, its pool thread is blocked.
 */
public class ThreadPoolFlightHotelAggregator extends AbstractFlightHotelAggregator implements AutoCloseable {

    public static final int DEFAULT_POOL_SIZE = 10;

    private final ThreadPoolExecutor executor;

    public ThreadPoolFlightHotelAggregator(List<TravelProvider> providers, int poolSize) {
        this(providers, poolSize, new SearchQueryValidator());
    }

    public ThreadPoolFlightHotelAggregator(List<TravelProvider> providers, int poolSize,
                                           SearchQueryValidator validator) {
        super(providers, validator);
        if (poolSize < 1) {
            throw new IllegalArgumentException("Pool size must be positive");
        }
        this.executor = new ThreadPoolExecutor(poolSize, poolSize, 0L, TimeUnit.MILLISECONDS,
                new LinkedBlockingQueue<>(), Thread.ofPlatform().name("tp-provider-", 0).factory());
    }

    @Override
    public AggregatedResult aggregateOffers(SearchQuery query) {
        validate(query);
        long start = System.nanoTime();
        List<TravelOffer> offers = collectOffers(executor, query);
        return buildResult(query, offers, start);
    }

    @Override
    public void close() {
        executor.close();
    }
}
