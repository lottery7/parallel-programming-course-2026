package lab3;

import java.util.concurrent.Executors;

/**
 * Your stage 2 solution. Run: ./run.sh --impl lab3.StudentAggregator --rate 100
 */
public class VirtualAggregator extends BaseAggregator {
    public VirtualAggregator(Kit kit) {
        super(kit,
                Executors.newVirtualThreadPerTaskExecutor(),
                Executors.newVirtualThreadPerTaskExecutor()
        );
    }
}
