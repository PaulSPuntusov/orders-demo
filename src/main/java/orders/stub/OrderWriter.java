package orders.stub;

import orders.db.Repository;
import orders.message.OrderEvent;
import orders.model.CustomerOrder;
import orders.model.OrderLine;

import java.time.Instant;

/**
 * Вторая половина заглушки: то же сообщение, что попало в {@link OrderStore},
 * укладывается в базу. По нему тесты проверяют, что заказ реально заведён.
 */
public class OrderWriter {

    private final Repository repository = new Repository();

    public void write(OrderEvent.Order order, String status) {
        if (repository.findOne(CustomerOrder.class, "number", order.number()) != null) {
            return; // сообщение могло прийти повторно — второй заказ не заводим
        }
        repository.save(CustomerOrder.builder()
                .number(order.number())
                .customerId(order.customerId())
                .amount(order.amount())
                .status(status)
                .createdAt(Instant.now())
                .build());

        if (order.lines() != null) {
            for (OrderEvent.Line line : order.lines()) {
                repository.save(OrderLine.builder()
                        .number(order.number())
                        .sku(line.sku())
                        .title(line.title())
                        .quantity(line.quantity())
                        .price(line.price())
                        .build());
            }
        }
    }

    /** Оплата пришла отдельно — обновляем заведённый заказ. */
    public void markPaid(OrderEvent.Payment payment) {
        CustomerOrder order = repository.findOne(CustomerOrder.class, "number", payment.orderNumber());
        if (order == null) {
            return;
        }
        order.setStatus(OrderStore.STATUS_PAID);
        order.setPaymentId(payment.paymentId());
        repository.save(order);
    }
}
