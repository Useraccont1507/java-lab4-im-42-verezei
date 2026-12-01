package ua.kpi.comsys.vthreads;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * Shared steps of the aggregation flow: validation, fan-out to providers
 * and packing of the result. Subclasses decide where provider calls run.
 */
public abstract class AbstractFlightHotelAggregator implements FlightHotelAggregator {

    static final String TRACE_PREFIX = "TRACE-FLIGHT-";

    protected final List<TravelProvider> providers;
    private final SearchQueryValidator validator;

    protected AbstractFlightHotelAggregator(List<TravelProvider> providers, SearchQueryValidator validator) {
        if (providers == null || providers.isEmpty()) {
            throw new IllegalArgumentException("At least one provider is required");
        }
        if (validator == null) {
            throw new IllegalArgumentException("Validator cannot be null");
        }
        this.providers = List.copyOf(providers);
        this.validator = validator;
    }

    protected void validate(SearchQuery query) {
        validator.validate(query);
    }

    /**
     * Submits every provider call to the executor and blocks until all of them finish.
     * A failed provider contributes no offers.
     */
    protected List<TravelOffer> collectOffers(ExecutorService executor, SearchQuery query) {
        List<Future<List<TravelOffer>>> calls = providers.stream()
                .map(provider -> executor.submit(() -> provider.search(query)))
                .toList();

        List<TravelOffer> offers = new ArrayList<>();
        for (Future<List<TravelOffer>> call : calls) {
            try {
                offers.addAll(call.get());
            } catch (ExecutionException e) {
                // provider failed, its offers are skipped
            } catch (InterruptedException e) {
                calls.forEach(c -> c.cancel(true));
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted while waiting for providers", e);
            }
        }
        return offers;
    }

    protected static AggregatedResult buildResult(SearchQuery query, List<TravelOffer> offers, long startNanos) {
        long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos);
        return new AggregatedResult(TRACE_PREFIX + UUID.randomUUID(), query, offers, elapsedMs);
    }
}
