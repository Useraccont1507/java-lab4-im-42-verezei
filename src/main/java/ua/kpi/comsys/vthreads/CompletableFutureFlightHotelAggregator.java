package ua.kpi.comsys.vthreads;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Asynchronous model: each provider call is a supplyAsync stage, the results
 * are combined with allOf without blocking the caller.
 */
public class CompletableFutureFlightHotelAggregator extends AbstractFlightHotelAggregator implements AutoCloseable {

    private final ExecutorService executor;

    public CompletableFutureFlightHotelAggregator(List<TravelProvider> providers, int poolSize) {
        this(providers, poolSize, new SearchQueryValidator());
    }

    public CompletableFutureFlightHotelAggregator(List<TravelProvider> providers, int poolSize,
                                                  SearchQueryValidator validator) {
        super(providers, validator);
        if (poolSize < 1) {
            throw new IllegalArgumentException("Pool size must be positive");
        }
        this.executor = Executors.newFixedThreadPool(poolSize,
                Thread.ofPlatform().name("cf-provider-", 0).factory());
    }

    /**
     * Validates the query right away and returns a future of the aggregated result.
     */
    public CompletableFuture<AggregatedResult> aggregateOffersAsync(SearchQuery query) {
        validate(query);
        long start = System.nanoTime();

        List<CompletableFuture<List<TravelOffer>>> calls = providers.stream()
                .map(provider -> CompletableFuture
                        .supplyAsync(() -> provider.search(query), executor)
                        .exceptionally(_ -> List.of()))
                .toList();

        return CompletableFuture.allOf(calls.toArray(CompletableFuture[]::new))
                .thenApply(_ -> {
                    List<TravelOffer> offers = calls.stream()
                            .flatMap(call -> call.join().stream())
                            .toList();
                    return buildResult(query, offers, start);
                });
    }

    @Override
    public AggregatedResult aggregateOffers(SearchQuery query) {
        return aggregateOffersAsync(query).join();
    }

    @Override
    public void close() {
        executor.close();
    }
}
