package lab3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ForkJoinPool;
import java.util.stream.IntStream;

class FirstParallelSol extends SingleThreadSol {
    private final int nThreads;
    private final ForkJoinPool pool;

    public FirstParallelSol(Schedule schedule, int nThreads) {
        super(schedule);
        this.nThreads = nThreads;
        pool = new ForkJoinPool(nThreads);
    }

    @Override
    public QueryResult execQuery(String query) throws Exception {
        var parsed = parseQuery(query);
        int airportFrom = parsed.airportFrom();
        int airportTo = parsed.airportTo();

        if (airportFrom == airportTo) {
            return new QueryResult(0, List.of());
        }

        var firstFlights = getFirstFlights(parsed);
        return pool.submit(() ->
                IntStream.range(0, nThreads)
                        .mapToObj(i -> search(i, airportFrom, airportTo, firstFlights))
                        .parallel()
                        .reduce(QueryResult::merge)
                        .orElseThrow()
        ).get();
    }

    private QueryResult search(
            int threadIdx, int airportFrom, int airportTo, List<Integer> firstFlights) {
        var nFirstFlights = firstFlights.size();
        var top10 = new PriorityQueue<Path>(Comparator.reverseOrder());
        long foundCount = 0;
        List<Integer> curPath = new ArrayList<>();
        var visited = new boolean[schedule.nAirports];
        visited[airportFrom] = true;
        for (int i = threadIdx; i < nFirstFlights; i += nThreads) {
            int flightId = firstFlights.get(i);
            visited[schedule.to(flightId)] = true;
            curPath.add(flightId);
            foundCount += search(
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
}
