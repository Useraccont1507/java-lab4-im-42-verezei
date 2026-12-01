package ua.kpi.comsys.vthreads;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.stream.LongStream;

import org.junit.jupiter.api.Test;

class LatencyStatsTest {

    private static final long MS = 1_000_000;

    @Test
    void computesNearestRankPercentiles() {
        long[] samples = LongStream.rangeClosed(1, 100).map(i -> (101 - i) * MS).toArray();

        LatencyStats stats = LatencyStats.fromNanos(samples);

        assertEquals(50.0, stats.p50());
        assertEquals(95.0, stats.p95());
        assertEquals(99.0, stats.p99());
        assertEquals(100.0, stats.max());
    }

    @Test
    void singleSampleIsEveryPercentile() {
        LatencyStats stats = LatencyStats.fromNanos(new long[] {7 * MS});

        assertEquals(new LatencyStats(7.0, 7.0, 7.0, 7.0), stats);
    }

    @Test
    void doesNotReorderInput() {
        long[] samples = {3, 1, 2};

        LatencyStats.fromNanos(samples);

        assertEquals(3, samples[0]);
    }

    @Test
    void rejectsEmptyInput() {
        assertThrows(IllegalArgumentException.class, () -> LatencyStats.fromNanos(new long[0]));
        assertThrows(IllegalArgumentException.class, () -> LatencyStats.fromNanos(null));
    }
}
