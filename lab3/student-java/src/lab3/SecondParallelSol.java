package lab3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.RecursiveTask;

class SecondParallelSol extends AbstractSolver {
    private final ForkJoinPool pool;
    private final int threshold;

    public SecondParallelSol(Schedule schedule, int nThreads, int threshold) {
        super(schedule);
        if (threshold < 1) {
            throw new IllegalArgumentException("Threshold must be positive");
        }
        this.threshold = threshold;
        pool = new ForkJoinPool(nThreads);
    }

    @Override
    public QueryResult execQuery(String query) {
        var parsed = parseQuery(query);
        int airportFrom = parsed.airportFrom();
        int airportTo = parsed.airportTo();

        var firstFlights = getFirstFlights(parsed);
        return pool.invoke(new SearchTask(
                airportFrom, airportTo, firstFlights, 0, firstFlights.size(), -1, Integer.MAX_VALUE
        ));
    }

    private long searchRange(
            int airportTo, List<Integer> flights, int start, int end, List<Integer> curFlights, int curPrice,
            boolean[] visited, PriorityQueue<Path> top10, int priceLimit
    ) {
        long count = 0;
        for (int i = start; i < end; i++) {
            int flightId = flights.get(i);
            int arrival = schedule.arr(flightId);
            curFlights.add(flightId);
            count += search(
                    schedule.to(flightId), airportTo, arrival + 60, arrival + 360,
                    curFlights, curPrice + schedule.price(flightId), visited, top10, priceLimit
            );
            curFlights.removeLast();
        }
        return count;
    }

    private long search(
            int airportFrom, int airportTo, int startMinutes, int endMinutes,
            List<Integer> curFlights, int curPrice, boolean[] visited, PriorityQueue<Path> top10, int priceLimit
    ) {
        if (airportFrom == airportTo || curFlights.size() == 2) {
            return searchLastFlight(airportFrom, airportTo, startMinutes, endMinutes, curFlights, curPrice, top10,
                    priceLimit);
        }

        visited[airportFrom] = true;
        var flights = getFlights(airportFrom, startMinutes, endMinutes, airport -> !visited[airport]);
        long count;
        if (flights.size() <= threshold) {
            count = searchRange(airportTo, flights, 0, flights.size(), curFlights, curPrice, visited, top10,
                    priceLimit);
        } else {
            int firstFlightId = curFlights.getFirst();
            int childPriceLimit = top10.size() < 10 ? priceLimit : Math.min(priceLimit, top10.element().price());
            var result = new SearchTask(
                    schedule.from(firstFlightId), airportTo, flights, 0, flights.size(), firstFlightId, childPriceLimit
            ).compute();
            for (Path route : result.top10()) {
                addToTop10(route, top10);
            }
            count = result.total();
        }
        visited[airportFrom] = false;
        return count;
    }

    private final class SearchTask extends RecursiveTask<QueryResult> {
        private final int airportFrom;
        private final int airportTo;
        private final List<Integer> flights;
        private final int start;
        private final int end;
        private final int firstFlightId;
        private final int priceLimit;

        SearchTask(
                int airportFrom, int airportTo, List<Integer> flights, int start, int end,
                int firstFlightId, int priceLimit
        ) {
            this.airportFrom = airportFrom;
            this.airportTo = airportTo;
            this.flights = flights;
            this.start = start;
            this.end = end;
            this.firstFlightId = firstFlightId;
            this.priceLimit = priceLimit;
        }

        @Override
        protected QueryResult compute() {
            if (airportFrom == airportTo) {
                return new QueryResult(0, List.of());
            }
            if (flights.isEmpty()) {
                return new QueryResult(0, List.of());
            }

            if (end - start <= threshold) {
                var top10 = new PriorityQueue<Path>(Comparator.reverseOrder());
                var visited = new boolean[schedule.nAirports];
                visited[airportFrom] = true;
                var curFlights = new ArrayList<Integer>(3);
                int curPrice = 0;
                if (firstFlightId != -1) {
                    curFlights.add(firstFlightId);
                    visited[schedule.to(firstFlightId)] = true;
                    curPrice = schedule.price(firstFlightId);
                }
                long count = searchRange(airportTo, flights, start, end, curFlights, curPrice, visited, top10,
                        priceLimit);
                return new QueryResult(count, top10.stream().sorted().toList());
            }

            int middle = start + (end - start) / 2;
            var left = new SearchTask(airportFrom, airportTo, flights, start, middle, firstFlightId, priceLimit);
            var right = new SearchTask(airportFrom, airportTo, flights, middle, end, firstFlightId, priceLimit);
            left.fork();
            var rightResult = right.compute();
            return QueryResult.merge(left.join(), rightResult);
        }
    }
}
