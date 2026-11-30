package lab3;

import java.util.Arrays;

record Path(
        int price,
        int minutes,
        int[] flights
) implements Comparable<Path> {
    @Override
    public int compareTo(Path other) {
        int cmp = Integer.compare(price, other.price);
        if (cmp != 0) {
            return cmp;
        }
        cmp = Integer.compare(minutes, other.minutes);
        if (cmp != 0) {
            return cmp;
        }
        return Arrays.compare(flights, other.flights);
    }
}
