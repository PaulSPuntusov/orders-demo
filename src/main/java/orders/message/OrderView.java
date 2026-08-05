package orders.message;

import java.math.BigDecimal;
import java.util.List;

/**
 * То, что заглушка отдаёт по REST. Собирается из сообщения и справочника покупателей,
 * а не копированием JSON-шаблона: поля видны в типах, лишним взяться неоткуда.
 */
public record OrderView(String number,
                        String customerId,
                        Customer customer,
                        BigDecimal amount,
                        String status,
                        String paymentId,
                        List<Line> lines) {

    public record Customer(String name, String email, String city) {
    }

    public record Line(String sku, String title, Integer quantity, BigDecimal price) {
    }

    /** Оплата приходит отдельным сообщением и меняет только статус и идентификатор платежа. */
    public OrderView paid(String paymentId) {
        return new OrderView(number, customerId, customer, amount, "PAID", paymentId, lines);
    }
}
