package lab3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

class SingleThreadSol extends AbstractSolver {
    public SingleThreadSol(Schedule schedule) {
        super(schedule);
    }

    @Override
    public QueryResult execQuery(String query) throws Exception {
        var parsed = parseQuery(query);
        var top10 = new PriorityQueue<Path>(Comparator.reverseOrder());
        var visited = new boolean[schedule.nAirports];

        var foundCount = search(
                parsed.airportFrom(), parsed.airportTo(),
                parsed.dayStart(), parsed.dayEnd(),
                new ArrayList<>(2), 0,
                visited, top10
        );

        return new QueryResult(foundCount, top10.stream().sorted().toList());
    }

    protected long search(
            int airportFrom, int airportTo,
            int startMinutes, int endMinutes,
            List<Integer> curFlights, int curPrice,
            boolean[] visited, PriorityQueue<Path> top10
    ) {
        if (airportFrom == airportTo || curFlights.size() == 2) {
            return searchLastFlight(airportFrom, airportTo, startMinutes, endMinutes, curFlights, curPrice, top10);
        }

        var flightsByDest = index.getOrDefault(airportFrom, Map.of());
        long count = 0;
        visited[airportFrom] = true;
        for (var entry : flightsByDest.entrySet()) {
            int destination = entry.getKey();
            if (visited[destination]) {
                continue;
            }
            for (int flightId : flightsWithDepartureBetween(entry.getValue(), startMinutes, endMinutes)) {
                int arrival = schedule.arr(flightId);
                curFlights.add(flightId);
                count += search(
                        destination, airportTo,
                        arrival + 60, arrival + 360,
                        curFlights, curPrice + schedule.price(flightId),
                        visited, top10
                );
                curFlights.removeLast();
            }
        }
        visited[airportFrom] = false;
        return count;
    }
}
