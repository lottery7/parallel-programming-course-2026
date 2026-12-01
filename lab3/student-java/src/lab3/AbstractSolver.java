package lab3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.concurrent.ExecutionException;
import java.util.function.IntPredicate;

abstract class AbstractSolver {
    protected final Schedule schedule;
    // (airport, airport, flights sorted by dep)
    protected final Map<Integer, Map<Integer, List<Integer>>> index;

    protected AbstractSolver(Schedule schedule) {
        this.schedule = schedule;
        index = buildIndex(schedule);
    }

    public abstract QueryResult execQuery(String query) throws Exception;

    private static Map<Integer, Map<Integer, List<Integer>>> buildIndex(Schedule schedule) {
        var index = new HashMap<Integer, Map<Integer, List<Integer>>>();
        for (int i = 0; i < schedule.nFlights; i++) {
            index.computeIfAbsent(schedule.from(i), _ -> new HashMap<>())
                    .computeIfAbsent(schedule.to(i), _ -> new ArrayList<>()).add(i);
        }
        for (var flightsByDestination : index.values()) {
            flightsByDestination.values().forEach(flights -> flights.sort(Comparator.comparingInt(schedule::dep)));
        }
        return index;
    }

    protected final Query parseQuery(String query) {
        var parts = query.split("\\s+");
        int airportFrom = schedule.airportId(parts[0]);
        int airportTo = schedule.airportId(parts[1]);
        int dayStart = Integer.parseInt(parts[2]) * 1440;
        return new Query(airportFrom, airportTo, dayStart, dayStart + 1439);
    }

    protected record Query(int airportFrom, int airportTo, int dayStart, int dayEnd) {
    }

    protected final List<Integer> getFirstFlights(Query query) {
        int airportFrom = query.airportFrom();
        return getFlights(airportFrom, query.dayStart(), query.dayEnd(), destination -> destination != airportFrom);
    }

    protected final List<Integer> getFlights(
            int airportFrom, int startMinutes, int endMinutes, IntPredicate eligibleDestination
    ) {
        var flights = new ArrayList<Integer>();
        for (var entry : index.getOrDefault(airportFrom, Map.of()).entrySet()) {
            if (eligibleDestination.test(entry.getKey())) {
                flights.addAll(flightsWithDepartureBetween(entry.getValue(), startMinutes, endMinutes));
            }
        }
        return flights;
    }

    protected final List<Integer> flightsWithDepartureBetween(
            List<Integer> flights, int startMinutes, int endMinutes
    ) {
        int start = firstDepartureAtOrAfter(flights, startMinutes);
        int end = firstDepartureAtOrAfter(flights, endMinutes + 1);
        return flights.subList(start, end);
    }

    private int firstDepartureAtOrAfter(List<Integer> flights, int minutes) {
        int start = -1;
        int end = flights.size();
        while (end - start > 1) {
            int middle = (start + end) / 2;
            if (schedule.dep(flights.get(middle)) < minutes) {
                start = middle;
            } else {
                end = middle;
            }
        }
        return end;
    }

    protected final long searchLastFlight(
            int currentAirport, int airportTo, int startMinutes, int endMinutes,
            List<Integer> curFlights, int curPrice, PriorityQueue<Path> top10
    ) {
        return searchLastFlight(
                currentAirport, airportTo, startMinutes, endMinutes, curFlights, curPrice, top10, Integer.MAX_VALUE
        );
    }

    protected final long searchLastFlight(
            int currentAirport, int airportTo, int startMinutes, int endMinutes,
            List<Integer> curFlights, int curPrice, PriorityQueue<Path> top10, int parentPriceLimit
    ) {
        if (currentAirport == airportTo) {
            if (curFlights.isEmpty()) {
                return 0;
            }
            addToTop10(curFlights, curPrice, top10);
            return 1;
        }

        var flightsToDest = index.getOrDefault(currentAirport, Map.of()).getOrDefault(airportTo, List.of());
        var flights = flightsWithDepartureBetween(flightsToDest, startMinutes, endMinutes);
        if (canReachTop10(curPrice, top10, parentPriceLimit)) {
            for (int flightId : flights) {
                int price = curPrice + schedule.price(flightId);
                if (canReachTop10(price, top10, parentPriceLimit)) {
                    curFlights.add(flightId);
                    addToTop10(curFlights, price, top10);
                    curFlights.removeLast();
                }
            }
        }
        return flights.size();
    }

    private static boolean canReachTop10(int price, PriorityQueue<Path> top10, int parentPriceLimit) {
        return price <= parentPriceLimit && (top10.size() < 10 || price <= top10.element().price());
    }

    protected void addToTop10(List<Integer> flights, int price, PriorityQueue<Path> top10) {
        int minutes = schedule.arr(flights.getLast()) - schedule.dep(flights.getFirst());
        var route = new Path(price, minutes, flights.stream().mapToInt(Integer::intValue).toArray());
        addToTop10(route, top10);
    }

    protected static void addToTop10(Path route, PriorityQueue<Path> top10) {
        if (top10.size() < 10 || route.compareTo(top10.element()) < 0) {
            top10.add(route);
            if (top10.size() > 10) {
                top10.remove();
            }
        }
    }
}
