package ua.kpi.comsys.vthreads;

import java.time.Clock;
import java.time.LocalDate;
import java.util.regex.Pattern;

public class SearchQueryValidator {

    private static final Pattern IATA_CODE = Pattern.compile("[A-Z]{3}");

    private final Clock clock;

    public SearchQueryValidator() {
        this(Clock.systemDefaultZone());
    }

    public SearchQueryValidator(Clock clock) {
        this.clock = clock;
    }

    public void validate(SearchQuery query) {
        if (query == null) {
            throw new IllegalArgumentException("Query cannot be null");
        }
        requireIataCode(query.origin(), "origin");
        requireIataCode(query.destination(), "destination");
        if (query.origin().equals(query.destination())) {
            throw new IllegalArgumentException("Destination must differ from origin");
        }
        requireDateInRange(query.date());
    }

    private static void requireIataCode(String code, String field) {
        if (code == null || !IATA_CODE.matcher(code).matches()) {
            throw new IllegalArgumentException(
                    "Invalid " + field + ": expected 3-letter uppercase IATA code, got " + code);
        }
    }

    private void requireDateInRange(LocalDate date) {
        if (date == null) {
            throw new IllegalArgumentException("Date cannot be null");
        }
        LocalDate today = LocalDate.now(clock);
        if (date.isBefore(today) || date.isAfter(today.plusYears(1))) {
            throw new IllegalArgumentException(
                    "Date must be between " + today + " and " + today.plusYears(1) + ", got " + date);
        }
    }
}
