package lab3;

import java.util.concurrent.Executors;

/**
 * Your stage 2 solution. Run: ./run.sh --impl lab3.StudentAggregator --rate 100
 */
public class FixedThreadPoolAggregator extends BaseAggregator {
    public FixedThreadPoolAggregator(Kit kit) {
        super(kit,
                Executors.newFixedThreadPool(kit.intOption("search_pool", 100)),
                Executors.newFixedThreadPool(kit.intOption("request_pool", 200))
        );
    }
}
