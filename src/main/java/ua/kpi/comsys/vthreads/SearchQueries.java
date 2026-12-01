package ua.kpi.comsys.vthreads;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Generates valid search queries for load tests.
 */
public final class SearchQueries {

    static final List<String> AIRPORTS = List.of("KBP", "LWO", "ODS", "LHR", "JFK", "CDG", "FRA", "WAW", "AMS", "IST");

    private SearchQueries() {
    }

    public static List<SearchQuery> random(int count, long seed, LocalDate today) {
        Random random = new Random(seed);
        List<SearchQuery> queries = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            int from = random.nextInt(AIRPORTS.size());
            int to = (from + 1 + random.nextInt(AIRPORTS.size() - 1)) % AIRPORTS.size();
            LocalDate date = today.plusDays(1 + random.nextInt(365));
            queries.add(new SearchQuery(AIRPORTS.get(from), AIRPORTS.get(to), date));
        }
        return queries;
    }
}
