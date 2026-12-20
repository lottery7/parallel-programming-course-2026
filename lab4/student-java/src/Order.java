public record Order(
        String id,
        String category,
        long amount,
        String status,
        String row
) {
    public static Order from(String row) {
        String[] parts = row.split(",", -1);

        if (parts.length != 4) {
            throw new IllegalArgumentException("Invalid field count");
        }

        if (parts[0].isBlank() || parts[1].isBlank()) {
            throw new IllegalArgumentException("Empty id or category");
        }

        if (!parts[2].matches("[0-9]+")) {
            throw new IllegalArgumentException("Invalid amount");
        }

        long amount = Long.parseLong(parts[2]);

        String status = parts[3];
        if (!status.equals("PAID") && !status.equals("PENDING") && !status.equals("CANCELLED")) {
            throw new IllegalArgumentException("Invalid status");
        }

        return new Order(parts[0], parts[1], amount, status, row);
    }
}