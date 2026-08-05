package orders.stub;

import orders.db.Repository;
import orders.message.OrderEvent;
import orders.message.OrderView;
import orders.model.Customer;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Хранилище заглушки: номер заказа -> то, что отдаётся по REST.
 * Здесь же живёт обогащение — данные покупателя подтягиваются из справочника shop.customer.
 */
public class OrderStore {

    /** Заказ дороже порога уходит на ручную проверку, остальные оплачиваются сразу. */
    public static final BigDecimal REVIEW_THRESHOLD = new BigDecimal("50000.00");

    public static final String STATUS_NEW = "NEW";
    public static final String STATUS_PAID = "PAID";
    public static final String STATUS_REVIEW = "REVIEW";

    private static final OrderView.Customer UNKNOWN_CUSTOMER =
            new OrderView.Customer("не найден в справочнике", "", "");

    private final Map<String, OrderView> orders = new ConcurrentHashMap<>();
    private final Repository repository = new Repository();

    /** Кладёт заказ из сообщения, обогащая его данными покупателя. */
    public OrderView put(OrderEvent.Order order) {
        OrderView view = new OrderView(
                order.number(),
                order.customerId(),
                lookupCustomer(order.customerId()),
                order.amount(),
                statusFor(order.amount()),
                null,
                lines(order));
        orders.put(order.number(), view);
        return view;
    }

    /** Оплата отдельным сообщением: заказ должен уже лежать в хранилище. */
    public OrderView pay(OrderEvent.Payment payment) {
        return orders.computeIfPresent(payment.orderNumber(),
                (number, view) -> view.paid(payment.paymentId()));
    }

    public OrderView get(String number) {
        return orders.get(number);
    }

    public Collection<OrderView> all() {
        return orders.values();
    }

    public int size() {
        return orders.size();
    }

    public void clear() {
        orders.clear();
    }

    public static String statusFor(BigDecimal amount) {
        if (amount == null) {
            return STATUS_NEW;
        }
        return amount.compareTo(REVIEW_THRESHOLD) > 0 ? STATUS_REVIEW : STATUS_PAID;
    }

    private OrderView.Customer lookupCustomer(String customerId) {
        if (customerId == null) {
            return UNKNOWN_CUSTOMER;
        }
        Customer found = repository.byId(Customer.class, customerId);
        return found == null
                ? UNKNOWN_CUSTOMER
                : new OrderView.Customer(found.getName(), found.getEmail(), found.getCity());
    }

    private List<OrderView.Line> lines(OrderEvent.Order order) {
        if (order.lines() == null) {
            return List.of();
        }
        return order.lines().stream()
                .map(line -> new OrderView.Line(line.sku(), line.title(), line.quantity(), line.price()))
                .toList();
    }
}
