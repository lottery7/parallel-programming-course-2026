package lab3;

import java.nio.file.Files;
import java.util.Arrays;
import java.util.stream.Collectors;

public class Stage1 {
    private static final int WARMUP_PASSES = 3;
    private static final int MEASUREMENT_PASSES = 5;

    public static void main(String... args) throws Exception {
        int nThreads = args.length == 0 ? 8 : Integer.parseInt(args[0]);
        var schedule = Schedule.open(java.nio.file.Path.of("../data/schedule.bin"));
//        AbstractSolver solver = new SingleThreadSol(schedule);
        AbstractSolver solver = args.length < 2
                ? new FirstParallelSol(schedule, nThreads)
                : new SecondParallelSol(schedule, nThreads, Integer.parseInt(args[1]));

        var queries = Files.readAllLines(java.nio.file.Path.of("../data/queries.txt"));
        for (int pass = 0; pass < WARMUP_PASSES; pass++) {
            for (String query : queries) {
                solver.execQuery(query);
            }
        }

        var results = new QueryResult[queries.size()];
        var measurementNanos = new long[queries.size()][MEASUREMENT_PASSES];
        for (int pass = 0; pass < MEASUREMENT_PASSES; pass++) {
            for (int i = 0; i < queries.size(); i++) {
                String query = queries.get(i);
                long startNanos = System.nanoTime();
                var result = solver.execQuery(query);
                measurementNanos[i][pass] = System.nanoTime() - startNanos;
                results[i] = result;
            }
        }

        for (int i = 0; i < queries.size(); i++) {
            var q = queries.get(i);
            var result = results[i];
            Arrays.sort(measurementNanos[i]);
            long medianMs = measurementNanos[i][MEASUREMENT_PASSES / 2] / 1_000_000;

            System.out.printf("Q%d %s count=%d ms=%d\n", i + 1, q, result.total(), medianMs);
            for (Path node : result.top10()) {
                String flights = Arrays.stream(node.flights())
                        .mapToObj(String::valueOf)
                        .collect(Collectors.joining("-"));
                System.out.printf("  %d %d %s%n",
                        node.price(), node.minutes(), flights);
            }
        }
    }
}
