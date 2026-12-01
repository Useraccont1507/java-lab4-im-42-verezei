package ua.kpi.comsys.vthreads;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class SearchQueryValidatorTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 1);

    private final SearchQueryValidator validator = new SearchQueryValidator(
            Clock.fixed(TODAY.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC));

    @Test
    void acceptsValidQuery() {
        assertDoesNotThrow(() -> validator.validate(new SearchQuery("KBP", "LHR", TODAY.plusDays(10))));
    }

    @Test
    void rejectsNullQuery() {
        assertThrows(IllegalArgumentException.class, () -> validator.validate(null));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"kbp", "Kbp", "KB", "KBPX", "K1P", " KBP", "КВП"})
    void rejectsInvalidOrigin(String origin) {
        assertThrows(IllegalArgumentException.class,
                () -> validator.validate(new SearchQuery(origin, "LHR", TODAY.plusDays(1))));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"lhr", "LH", "LHRR", "L-R"})
    void rejectsInvalidDestination(String destination) {
        assertThrows(IllegalArgumentException.class,
                () -> validator.validate(new SearchQuery("KBP", destination, TODAY.plusDays(1))));
    }

    @Test
    void rejectsSameOriginAndDestination() {
        assertThrows(IllegalArgumentException.class,
                () -> validator.validate(new SearchQuery("JFK", "JFK", TODAY.plusDays(1))));
    }

    @Test
    void rejectsNullDate() {
        assertThrows(IllegalArgumentException.class,
                () -> validator.validate(new SearchQuery("KBP", "LHR", null)));
    }

    @Test
    void rejectsPastDate() {
        assertThrows(IllegalArgumentException.class,
                () -> validator.validate(new SearchQuery("KBP", "LHR", TODAY.minusDays(1))));
    }

    @Test
    void rejectsDateMoreThanYearAhead() {
        assertThrows(IllegalArgumentException.class,
                () -> validator.validate(new SearchQuery("KBP", "LHR", TODAY.plusYears(1).plusDays(1))));
    }

    @Test
    void acceptsRangeBoundaries() {
        assertDoesNotThrow(() -> validator.validate(new SearchQuery("KBP", "LHR", TODAY)));
        assertDoesNotThrow(() -> validator.validate(new SearchQuery("KBP", "LHR", TODAY.plusYears(1))));
    }
}
