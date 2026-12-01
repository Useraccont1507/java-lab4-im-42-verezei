package ua.kpi.comsys.vthreads;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

class SearchQueriesTest {

    @Test
    void generatesOnlyValidQueries() {
        SearchQueryValidator validator = new SearchQueryValidator();

        List<SearchQuery> queries = SearchQueries.random(5_000, 3, LocalDate.now());

        assertEquals(5_000, queries.size());
        queries.forEach(query -> assertDoesNotThrow(() -> validator.validate(query)));
    }

    @Test
    void sameSeedGivesSameQueries() {
        LocalDate today = LocalDate.now();

        assertEquals(SearchQueries.random(50, 9, today), SearchQueries.random(50, 9, today));
        assertNotEquals(SearchQueries.random(50, 9, today), SearchQueries.random(50, 10, today));
    }
}
