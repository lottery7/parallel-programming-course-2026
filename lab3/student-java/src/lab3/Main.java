package lab3;

import java.nio.file.Files;
import java.util.Arrays;
import java.util.stream.Collectors;

public class Main {
    public static void main(String... args) throws Exception {
        var schedule = Schedule.open(java.nio.file.Path.of("../data/schedule.bin"));
        var singleThreadSol = new SingleThreadSol(schedule);

        var queries = Files.readAllLines(java.nio.file.Path.of("../data/queries.txt"));
        for (int i = 0; i < queries.size(); i++) {
            var q = queries.get(i);
            long startNanos = System.nanoTime();
            var result = singleThreadSol.execQuery(q);
            long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000;

            System.out.printf("Q%d %s count=%d ms=%d\n", i + 1, q, result.total(), elapsedMs);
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
