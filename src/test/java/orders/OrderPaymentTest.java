package orders;

import io.qameta.allure.Description;
import io.qameta.allure.Feature;
import orders.message.OrderEvent;
import orders.message.OrderView;
import orders.model.CustomerOrder;
import orders.stub.OrderStore;
import orders.support.KafkaSender;
import orders.support.Orders;
import orders.support.OrdersApi;
import org.testng.annotations.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Склейка двух сообщений: заказ приходит одним событием, оплата — другим. */
@Feature("Оплата отдельным событием")
public class OrderPaymentTest extends BaseTest {

    private static final String CREATED = "orders.created";
    private static final String PAID = "orders.paid";

    @Test
    @Description("Оплата переводит заказ с ручной проверки в оплаченный")
    public void paymentMovesReviewToPaid() {
        OrderEvent.Order order = Orders.order(Orders.nextNumber(), Orders.CUSTOMER_MOSCOW, "120000.00");
        KafkaSender.send(CREATED, Orders.created(order));

        OrderView beforePayment = OrdersApi.awaitOrder(order.number());
        assertThat(beforePayment).isNotNull();
        assertThat(beforePayment.status()).isEqualTo(OrderStore.STATUS_REVIEW);
        assertThat(beforePayment.paymentId()).isNull();

        KafkaSender.send(PAID, Orders.paid(order.number(), "120000.00"));

        OrderView afterPayment = OrdersApi.awaitStatus(order.number(), OrderStore.STATUS_PAID);
        assertThat(afterPayment).isNotNull();
        assertThat(afterPayment.status()).isEqualTo(OrderStore.STATUS_PAID);
        assertThat(afterPayment.paymentId()).startsWith("PAY-");
    }

    @Test
    @Description("Идентификатор платежа доезжает до базы")
    public void paymentIdReachesDatabase() {
        OrderEvent.Order order = Orders.order(Orders.nextNumber(), Orders.CUSTOMER_KAZAN, "88000.00");
        KafkaSender.send(CREATED, Orders.created(order));
        OrdersApi.awaitOrder(order.number());

        KafkaSender.send(PAID, Orders.paid(order.number(), "88000.00"));
        OrderView paid = OrdersApi.awaitStatus(order.number(), OrderStore.STATUS_PAID);
        assertThat(paid).isNotNull();

        CustomerOrder stored = null;
        for (int attempt = 0; attempt < 30; attempt++) {
            stored = repository.findOne(CustomerOrder.class, "number", order.number());
            if (stored != null && OrderStore.STATUS_PAID.equals(stored.getStatus())) {
                break;
            }
            sleep();
        }

        assertThat(stored).isNotNull();
        assertThat(stored.getStatus()).isEqualTo(OrderStore.STATUS_PAID);
        assertThat(stored.getPaymentId()).isEqualTo(paid.paymentId());
    }

    @Test
    @Description("Оплата неизвестного заказа не создаёт запись")
    public void paymentForUnknownOrderIsIgnored() {
        String unknown = Orders.nextNumber();
        KafkaSender.send(PAID, Orders.paid(unknown, "1000.00"));
        sleep();
        sleep();

        assertThat(OrdersApi.orderOrNull(unknown)).isNull();
        assertThat(repository.findOne(CustomerOrder.class, "number", unknown)).isNull();
    }

    private void sleep() {
        try {
            Thread.sleep(500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
