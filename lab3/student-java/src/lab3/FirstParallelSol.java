package lab3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.concurrent.ForkJoinPool;
import java.util.stream.IntStream;

class FirstParallelSol {
    private final Schedule schedule;
    // (airport, airport, flights sorted by dep)
    private final Map<Integer, Map<Integer, List<Integer>>> index = new HashMap<>();
    private final int nThreads;
    private final ForkJoinPool pool;

    public FirstParallelSol(Schedule schedule, int nThreads) {
        this.schedule = schedule;
        for (int i = 0; i < schedule.nFlights; i++) {
            index.computeIfAbsent(schedule.from(i), _ -> new HashMap<>())
                    .computeIfAbsent(schedule.to(i), _ -> new ArrayList<>()).add(i);
        }
        for (var flightsByDestination : index.values()) {
            flightsByDestination.values().forEach(flights -> flights.sort(Comparator.comparingInt(schedule::dep)));
        }
        this.nThreads = nThreads;
        pool = new ForkJoinPool(nThreads);
    }

    public QueryResult execQuery(String query) throws Exception {
        var parts = query.split("\\s+");
        int airportFrom = schedule.airportId(parts[0]);
        int airportTo = schedule.airportId(parts[1]);
        int startDay = Integer.parseInt(parts[2]);

        if (airportFrom == airportTo) {
            return new QueryResult(0, List.of());
        }

        int dayStart = startDay * 1440;
        int dayEnd = dayStart + 1439;
        var flightsByDest = index.getOrDefault(airportFrom, Map.of());
        var firstFlights = new ArrayList<Integer>();
        for (var entry : flightsByDest.entrySet()) {
            if (entry.getKey() != airportFrom) {
                firstFlights.addAll(flightsWithDepartureBetween(entry.getValue(), dayStart, dayEnd));
            }
        }
        return pool.submit(() ->
                IntStream.range(0, nThreads)
                        .mapToObj(i -> startTask(i, airportFrom, airportTo, firstFlights))
                        .parallel()
                        .reduce(QueryResult::merge)
                        .orElseThrow()
        ).get();
    }

    public QueryResult startTask(
            int threadIdx, int airportFrom, int airportTo, List<Integer> firstFlights) {
        var nFirstFlights = firstFlights.size();
        var rangeStart = threadIdx * nFirstFlights / nThreads;
        var rangeEnd = Math.min((threadIdx + 1) * nFirstFlights / nThreads, nFirstFlights);
        var top10 = new PriorityQueue<Path>(Comparator.reverseOrder());
        long foundCount = 0;
        List<Integer> curPath = new ArrayList<>();
        var visited = new boolean[schedule.nAirports];
        visited[airportFrom] = true;
        for (int i = rangeStart; i < rangeEnd; i++) {
            int flightId = firstFlights.get(i);
            visited[schedule.to(flightId)] = true;
            curPath.add(flightId);
            foundCount += dfs(
                    schedule.to(flightId), airportTo,
                    schedule.arr(flightId) + 60, schedule.arr(flightId) + 360,
                    curPath, schedule.price(flightId),
                    visited, top10
            );
            visited[schedule.to(flightId)] = false;
            curPath.removeLast();
        }

        return new QueryResult(foundCount, top10.stream().sorted().toList());
    }

    private long dfs(
            int airportFrom, int airportTo,
            int startMinutes, int endMinutes,
            List<Integer> curFlights, int curPrice,
            boolean[] visited, PriorityQueue<Path> top10
    ) {
        if (airportFrom == airportTo) {
            if (curFlights.isEmpty()) {
                return 0;
            }
            addToTop10(curFlights, curPrice, top10);
            return 1;
        }

        var flightsByDest = index.getOrDefault(airportFrom, Map.of());
        if (curFlights.size() == 2) {
            var flightsToDest = flightsByDest.getOrDefault(airportTo, List.of());
            var flights = flightsWithDepartureBetween(flightsToDest, startMinutes, endMinutes);
            if (canReachTop10(curPrice, top10)) {
                for (int flightId : flights) {
                    int price = curPrice + schedule.price(flightId);
                    if (canReachTop10(price, top10)) {
                        curFlights.add(flightId);
                        addToTop10(curFlights, price, top10);
                        curFlights.removeLast();
                    }
                }
            }
            return flights.size();
        }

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
                count += dfs(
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

    private List<Integer> flightsWithDepartureBetween(List<Integer> flights, int startMinutes, int endMinutes) {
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

    private static boolean canReachTop10(int price, PriorityQueue<Path> top10) {
        return top10.size() < 10 || price <= top10.element().price();
    }

    private void addToTop10(List<Integer> flights, int price, PriorityQueue<Path> top10) {
        int minutes = schedule.arr(flights.getLast()) - schedule.dep(flights.getFirst());
        var route = new Path(price, minutes, flights.stream().mapToInt(Integer::intValue).toArray());
        if (top10.size() < 10 || route.compareTo(top10.element()) < 0) {
            top10.add(route);
            if (top10.size() > 10) {
                top10.remove();
            }
        }
    }
}
