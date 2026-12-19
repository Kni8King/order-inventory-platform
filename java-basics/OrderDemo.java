import java.math.BigDecimal;
import java.util.*;
import java.util.stream.*;

public class OrderDemo {

    // An enum: a fixed list of allowed statuses
    enum OrderStatus { CREATED, PAID, SHIPPED, CANCELLED }

    // A record: immutable data. Java writes the constructor, getters, equals, hashCode, toString
    record OrderItem(String sku, int quantity, BigDecimal unitPrice) {
        OrderItem {
            if (quantity <= 0) throw new IllegalArgumentException("Quantity must be positive");
        }
        BigDecimal lineTotal() {
            return unitPrice.multiply(BigDecimal.valueOf(quantity));
        }
    }

    record Order(String orderId, String customerId, List<OrderItem> items, OrderStatus status) {
        Order {
            items = List.copyOf(items); // makes the list unchangeable too
        }
        BigDecimal total() {
            return items.stream()
                    .map(OrderItem::lineTotal)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
        }
    }

    // A normal class: stock changes over time, so it can't be a record
    static class InventoryItem {
        private final String sku;
        private int available;

        InventoryItem(String sku, int available) {
            this.sku = sku;
            this.available = available;
        }

        void reserve(int quantity) {
            if (quantity > available) {
                throw new IllegalStateException("Not enough stock for " + sku
                        + ": wanted " + quantity + ", have " + available);
            }
            available -= quantity;
        }

        int getAvailable() { return available; }
        String getSku() { return sku; }
    }

    public static void main(String[] args) {
        // A Map: look up inventory by SKU
        Map<String, InventoryItem> inventory = new HashMap<>();
        inventory.put("LAPTOP", new InventoryItem("LAPTOP", 5));
        inventory.put("MOUSE", new InventoryItem("MOUSE", 50));
        inventory.put("MONITOR", new InventoryItem("MONITOR", 2));

        // A List of orders
        List<Order> orders = List.of(
            new Order("O-1", "C-100", List.of(
                new OrderItem("LAPTOP", 1, new BigDecimal("999.99")),
                new OrderItem("MOUSE", 2, new BigDecimal("19.99"))), OrderStatus.PAID),
            new Order("O-2", "C-200", List.of(
                new OrderItem("MONITOR", 1, new BigDecimal("249.00"))), OrderStatus.CREATED),
            new Order("O-3", "C-100", List.of(
                new OrderItem("MOUSE", 1, new BigDecimal("19.99"))), OrderStatus.SHIPPED)
        );

        System.out.println("=== 1. Order totals ===");
        orders.forEach(o -> System.out.println(o.orderId() + " total = $" + o.total()));

        System.out.println("\n=== 2. Paid or shipped orders (filter + map) ===");
        orders.stream()
              .filter(o -> o.status() == OrderStatus.PAID || o.status() == OrderStatus.SHIPPED)
              .map(Order::orderId)
              .forEach(System.out::println);

        System.out.println("\n=== 3. Total spent per customer (groupingBy) ===");
        Map<String, BigDecimal> spentByCustomer = orders.stream()
            .collect(Collectors.groupingBy(Order::customerId, TreeMap::new,
                     Collectors.reducing(BigDecimal.ZERO, Order::total, BigDecimal::add)));
        System.out.println(spentByCustomer);

        System.out.println("\n=== 4. Find an order (Optional) ===");
        System.out.println(findOrder(orders, "O-2").map(o -> "Found " + o.orderId()).orElse("Not found"));
        System.out.println(findOrder(orders, "O-99").map(o -> "Found " + o.orderId()).orElse("Not found"));

        System.out.println("\n=== 5. Reserve stock ===");
        for (Order order : orders) {
            for (OrderItem item : order.items()) {
                inventory.get(item.sku()).reserve(item.quantity());
            }
        }
        inventory.values().stream()
            .sorted(Comparator.comparing(InventoryItem::getSku))
            .forEach(i -> System.out.println(i.getSku() + " left: " + i.getAvailable()));
        try {
            inventory.get("MONITOR").reserve(5);
        } catch (IllegalStateException e) {
            System.out.println("Error: " + e.getMessage());
        }

        System.out.println("\n=== 6. Records get equals() for free ===");
        OrderItem a = new OrderItem("MOUSE", 1, new BigDecimal("19.99"));
        OrderItem b = new OrderItem("MOUSE", 1, new BigDecimal("19.99"));
        System.out.println("Records equal? " + a.equals(b));
        InventoryItem x = new InventoryItem("MOUSE", 10);
        InventoryItem y = new InventoryItem("MOUSE", 10);
        System.out.println("Plain classes equal? " + x.equals(y));

        System.out.println("\n=== 7. Validation ===");
        try {
            new OrderItem("LAPTOP", 0, new BigDecimal("999.99"));
        } catch (IllegalArgumentException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    // Returns Optional instead of null
    static Optional<Order> findOrder(List<Order> orders, String id) {
        return orders.stream().filter(o -> o.orderId().equals(id)).findFirst();
    }
}