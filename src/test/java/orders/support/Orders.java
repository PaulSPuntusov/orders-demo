package orders.support;

import orders.message.OrderEvent;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/** Сборка тестовых заказов. Номера уникальны в пределах прогона, данные синтетические. */
public final class Orders {

    public static final String CUSTOMER_MOSCOW = "C-0001";
    public static final String CUSTOMER_KAZAN = "C-0002";

    private static final AtomicInteger COUNTER = new AtomicInteger(1);

    private Orders() {
    }

    public static String nextNumber() {
        return "ORD-" + System.currentTimeMillis() + "-" + COUNTER.getAndIncrement();
    }

    public static OrderEvent.Order order(String number, String customerId, String amount) {
        return new OrderEvent.Order(number, customerId, new BigDecimal(amount), List.of(
                new OrderEvent.Line("SKU-01", "Кружка керамическая", 2, new BigDecimal("450.00")),
                new OrderEvent.Line("SKU-02", "Чайник заварочный", 1, new BigDecimal("1200.00"))));
    }

    public static OrderEvent created(OrderEvent.Order order) {
        return new OrderEvent(UUID.randomUUID().toString(), OrderEvent.ORDER_CREATED, order, null, null);
    }

    public static OrderEvent bulk(List<OrderEvent.Order> orders) {
        return new OrderEvent(UUID.randomUUID().toString(), OrderEvent.ORDERS_BULK, null, null, orders);
    }

    public static OrderEvent paid(String orderNumber, String amount) {
        OrderEvent.Payment payment = new OrderEvent.Payment(
                orderNumber, "PAY-" + UUID.randomUUID(), new BigDecimal(amount));
        return new OrderEvent(UUID.randomUUID().toString(), OrderEvent.ORDER_PAID, null, payment, null);
    }
}
