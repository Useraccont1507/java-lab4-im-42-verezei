package ua.kpi.comsys.vthreads;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Virtual thread model: every provider call gets its own virtual thread.
 * A blocked virtual thread releases its carrier, so no OS thread waits on I/O.
 * The executor lives only for one request and is closed by try-with-resources.
 */
public class VirtualThreadFlightHotelAggregator extends AbstractFlightHotelAggregator {

    public VirtualThreadFlightHotelAggregator(List<TravelProvider> providers) {
        this(providers, new SearchQueryValidator());
    }

    public VirtualThreadFlightHotelAggregator(List<TravelProvider> providers, SearchQueryValidator validator) {
        super(providers, validator);
    }

    @Override
    public AggregatedResult aggregateOffers(SearchQuery query) {
        validate(query);
        long start = System.nanoTime();
        List<TravelOffer> offers;
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            offers = collectOffers(executor, query);
        }
        return buildResult(query, offers, start);
    }
}
