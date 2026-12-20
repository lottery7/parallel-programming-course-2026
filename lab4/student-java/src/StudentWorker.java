import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

final class StudentWorker {

    static int partition(String category, int partitions) {
        return Math.floorMod(category.hashCode(), partitions);
    }

    static void map(Broker.Chunk chunk, int partitions, int level, Broker broker) throws Exception {
        Map<String, Long> result = new HashMap<>();
        for (var row : chunk.rows()) {
            Order order;
            try {
                order = Order.from(row);
            } catch (IllegalArgumentException e) {
                broker.dlq(row);
                continue;
            }
            if (order.status().equals("PAID")) {
                if (level == 1) {
                    broker.append(partition(order.category(), partitions), order.id(), order.category(), order.amount());
                }
                if (level >= 2) {
                    result.merge(order.category(), order.amount(), Long::sum);
                }
            }
        }
        if (level >= 2) {
            for (var entry : result.entrySet()) {
                broker.append(
                        partition(entry.getKey(), partitions),
                        chunk.id() + ":" + entry.getKey(),
                        entry.getKey(),
                        entry.getValue()
                );
            }
        }
        broker.ack(chunk.tag());
    }

    static void reduce(int partition, int level, Broker broker) throws Exception {
        Set<String> processedKeys = new HashSet<>();
        Map<String, Long> result = new HashMap<>();
        int offset = broker.offset(partition);
        while (true) {
            var batch = broker.read(partition, offset, 100);
            if (batch.state() == Broker.State.EOF) {
                break;
            }
            if (batch.state() == Broker.State.WAIT) {
                Thread.sleep(10);
                continue;
            }
            for (var record : batch.records()) {
                offset = record.offset() + 1;
                if (level == 4 && !processedKeys.add(record.key())) {
                    continue;
                }
                result.merge(record.category(), record.value(), Long::sum);
            }
            broker.commit(partition, offset);
        }
        for (var entry : result.entrySet()) {
            if (entry.getValue() > 0) {
                broker.result(partition, entry.getKey(), entry.getValue());
            }
        }
    }
}
