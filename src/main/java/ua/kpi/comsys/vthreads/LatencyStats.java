package ua.kpi.comsys.vthreads;

import java.util.Arrays;

/**
 * Latency percentiles in milliseconds, nearest-rank method.
 */
public record LatencyStats(double p50, double p95, double p99, double max) {

    public static LatencyStats fromNanos(long[] latenciesNanos) {
        if (latenciesNanos == null || latenciesNanos.length == 0) {
            throw new IllegalArgumentException("No latency samples");
        }
        long[] sorted = latenciesNanos.clone();
        Arrays.sort(sorted);
        return new LatencyStats(
                toMillis(percentile(sorted, 50)),
                toMillis(percentile(sorted, 95)),
                toMillis(percentile(sorted, 99)),
                toMillis(sorted[sorted.length - 1]));
    }

    static long percentile(long[] sorted, double p) {
        int rank = (int) Math.ceil(p / 100.0 * sorted.length);
        return sorted[Math.max(rank, 1) - 1];
    }

    private static double toMillis(long nanos) {
        return nanos / 1_000_000.0;
    }
}
