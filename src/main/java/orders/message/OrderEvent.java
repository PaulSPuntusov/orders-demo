package orders.message;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;
import java.util.List;

/**
 * Формат сообщений стенда. Одна плоская структура на три события — какое именно,
 * говорит eventType, а заполненным приходит соответствующее поле.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record OrderEvent(String eventId,
                         String eventType,
                         Order order,
                         Payment payment,
                         List<Order> orders) {

    public static final String ORDER_CREATED = "ORDER_CREATED";
    public static final String ORDER_PAID = "ORDER_PAID";
    public static final String ORDERS_BULK = "ORDERS_BULK";

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Order(String number,
                        String customerId,
                        BigDecimal amount,
                        List<Line> lines) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Line(String sku,
                       String title,
                       Integer quantity,
                       BigDecimal price) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Payment(String orderNumber,
                          String paymentId,
                          BigDecimal amount) {
    }
}
