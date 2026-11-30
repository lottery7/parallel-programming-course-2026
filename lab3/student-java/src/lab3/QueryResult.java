package lab3;

import java.util.List;

record QueryResult(
        long total,
        List<Path> top10
) {
}
