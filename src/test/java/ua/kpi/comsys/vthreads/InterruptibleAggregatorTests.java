package ua.kpi.comsys.vthreads;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

final class InterruptibleAggregatorTests {

    private InterruptibleAggregatorTests() {
    }

    /**
     * Interrupts a caller blocked in aggregateOffers and checks that it gives up
     * with the flag kept and that running provider calls are cancelled.
     */
    static void assertCallerInterruptCancelsProviders(FlightHotelAggregator aggregator, StubProvider slow)
            throws InterruptedException {
        AtomicReference<Throwable> error = new AtomicReference<>();
        AtomicBoolean flagKept = new AtomicBoolean();

        Thread caller = Thread.ofPlatform().start(() -> {
            try {
                aggregator.aggregateOffers(AggregatorContractTest.QUERY);
            } catch (Throwable t) {
                error.set(t);
                flagKept.set(Thread.currentThread().isInterrupted());
            }
        });
        while (slow.calls.get() == 0) {
            Thread.onSpinWait();
        }
        caller.interrupt();
        caller.join(5_000);

        assertInstanceOf(IllegalStateException.class, error.get());
        assertTrue(flagKept.get());
        long deadline = System.nanoTime() + 2_000_000_000L;
        while (slow.interrupted.get() == 0 && System.nanoTime() < deadline) {
            Thread.onSpinWait();
        }
        assertEquals(1, slow.interrupted.get());
    }
}
