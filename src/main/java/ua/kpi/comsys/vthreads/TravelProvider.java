package ua.kpi.comsys.vthreads;

import java.util.List;

public interface TravelProvider {

    String name();

    List<TravelOffer> search(SearchQuery query);
}
