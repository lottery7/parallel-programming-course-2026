package lab3;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;

/**
 * Your stage 2 solution. Run: ./run.sh --impl lab3.StudentAggregator --rate 100
 */
public class BaseAggregator implements Aggregator {
    private static final int ATTEMPTS = 2;
    private final Kit kit;
    private final ExecutorService searchPool;
    private final ExecutorService requestPool;
    private final Map<String, Semaphore> semaphores = new HashMap<>();

    public BaseAggregator(Kit kit, ExecutorService searchPool, ExecutorService requestPool) {
        this.kit = kit;
        this.searchPool = searchPool;
        this.requestPool = requestPool;
        for (var entry : kit.limits().entrySet()) {
            semaphores.put(entry.getKey(), new Semaphore(entry.getValue()));
        }
    }

    private Answer.RouteResult routeResult(Search.Route route, Map<PriceKey, PriceResult> results) {
        int totalPrice = 0;
        boolean unpriced = false;

        for (var flight : route.flights()) {
            var result = results.get(flight.priceKey());

            if (result == null) {
                unpriced = true;
                continue;
            }

            int price = result.priceOf(flight.id());
            if (price == -1) {
                return Answer.RouteResult.NO_SEATS;
            }

            totalPrice += price;
        }

        return unpriced
                ? Answer.RouteResult.UNPRICED
                : Answer.RouteResult.priced(totalPrice);
    }

    private PriceResult fetchPrice(Search s, PriceKey q) throws InterruptedException {
        var sem = semaphores.get(q.airline());
        long remaining = s.remaining().minusMillis(10).toNanos();
        if (remaining <= 0 || !sem.tryAcquire(remaining, TimeUnit.NANOSECONDS)) {
            return PriceResult.TIMEOUT;
        }
        try {
            for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
                remaining = s.remaining().minusMillis(10).toNanos();
                if (remaining <= 0) {
                    return PriceResult.TIMEOUT;
                }

                var result = kit.client().get(q, s.id(), Duration.ofNanos(remaining));
                if (result.kind() != PriceResult.Kind.ERR) {
                    return result;
                }
            }
            return PriceResult.ERR;
        } finally {
            sem.release();
        }
    }

    private Answer doSearch(Search s) {
        List<PriceKey> queries = s.routes().stream()
                .flatMap(r -> r.flights().stream().map(Flight::priceKey))
                .distinct()
                .toList();

        List<Callable<PriceResult>> tasks = new ArrayList<>();
        for (var q : queries) {
            tasks.add(() -> fetchPrice(s, q));
        }

        List<Future<PriceResult>> priceResults;
        try {
            priceResults = requestPool.invokeAll(tasks, s.remaining().minusMillis(5).toNanos(), TimeUnit.NANOSECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new CompletionException(e);
        }

        Map<PriceKey, PriceResult> successfulResults = new HashMap<>();
        for (int i = 0; i < queries.size(); i++) {
            var r = priceResults.get(i);
            if (r.state() == Future.State.SUCCESS && r.resultNow().ok()) {
                successfulResults.put(queries.get(i), r.resultNow());
            }
        }

        List<Answer.RouteResult> routeResults = s.routes().stream()
                .map(route -> routeResult(route, successfulResults))
                .toList();

        return Answer.of(s, routeResults);
    }

    @Override
    public CompletableFuture<Answer> search(Search s) {
        return CompletableFuture.supplyAsync(() -> doSearch(s), searchPool);
    }

    @Override
    public void close() {
        searchPool.close();
        requestPool.close();
    }
}
