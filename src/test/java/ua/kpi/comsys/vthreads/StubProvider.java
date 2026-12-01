package ua.kpi.comsys.vthreads;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

/**
 * Test provider with fixed delay and outcome that remembers how it was called.
 */
class StubProvider implements TravelProvider {

    private final String name;
    private final long delayMs;
    private final int offerCount;
    private final boolean fails;

    final AtomicInteger calls = new AtomicInteger();
    final AtomicInteger interrupted = new AtomicInteger();
    final Set<Thread> threads = ConcurrentHashMap.newKeySet();

    private StubProvider(String name, long delayMs, int offerCount, boolean fails) {
        this.name = name;
        this.delayMs = delayMs;
        this.offerCount = offerCount;
        this.fails = fails;
    }

    static StubProvider ok(String name, long delayMs, int offerCount) {
        return new StubProvider(name, delayMs, offerCount, false);
    }

    static StubProvider failing(String name, long delayMs) {
        return new StubProvider(name, delayMs, 0, true);
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public List<TravelOffer> search(SearchQuery query) {
        calls.incrementAndGet();
        threads.add(Thread.currentThread());
        try {
            Thread.sleep(delayMs);
        } catch (InterruptedException e) {
            interrupted.incrementAndGet();
            Thread.currentThread().interrupt();
            throw new RuntimeException("Provider interrupted", e);
        }
        if (fails) {
            throw new RuntimeException("Provider timeout");
        }
        return IntStream.rangeClosed(1, offerCount)
                .mapToObj(i -> new TravelOffer(name, new BigDecimal("100.00"), 4.5, name + " #" + i))
                .toList();
    }
}
