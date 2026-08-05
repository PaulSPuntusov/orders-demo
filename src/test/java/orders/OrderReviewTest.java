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

/** Решение заглушки по сумме: дорогой заказ уходит на ручную проверку. */
@Feature("Порог ручной проверки")
public class OrderReviewTest extends BaseTest {

    private static final String TOPIC = "orders.created";

    @Test
    @Description("Заказ дешевле порога оплачивается сразу")
    public void cheapOrderIsPaid() {
        OrderEvent.Order order = Orders.order(Orders.nextNumber(), Orders.CUSTOMER_MOSCOW, "49999.99");
        KafkaSender.send(TOPIC, Orders.created(order));

        OrderView view = OrdersApi.awaitOrder(order.number());

        assertThat(view).isNotNull();
        assertThat(view.status()).isEqualTo(OrderStore.STATUS_PAID);
    }

    @Test
    @Description("Заказ дороже порога уходит на ручную проверку")
    public void expensiveOrderGoesToReview() {
        OrderEvent.Order order = Orders.order(Orders.nextNumber(), Orders.CUSTOMER_KAZAN, "50000.01");
        KafkaSender.send(TOPIC, Orders.created(order));

        OrderView view = OrdersApi.awaitOrder(order.number());

        assertThat(view).isNotNull();
        assertThat(view.status()).isEqualTo(OrderStore.STATUS_REVIEW);
    }

    @Test
    @Description("Сумма ровно на пороге считается допустимой")
    public void amountOnThresholdIsPaid() {
        OrderEvent.Order order = Orders.order(Orders.nextNumber(), Orders.CUSTOMER_MOSCOW, "50000.00");
        KafkaSender.send(TOPIC, Orders.created(order));

        OrderView view = OrdersApi.awaitOrder(order.number());

        assertThat(view).isNotNull();
        // сравниваем численно: у BigDecimal equals учитывает масштаб, 50000.0 != 50000.00
        assertThat(view.amount()).isEqualByComparingTo(OrderStore.REVIEW_THRESHOLD);
        assertThat(view.status()).isEqualTo(OrderStore.STATUS_PAID);
    }

    @Test
    @Description("Статус из ответа совпадает со статусом в базе")
    public void statusMatchesDatabase() {
        OrderEvent.Order order = Orders.order(Orders.nextNumber(), Orders.CUSTOMER_MOSCOW, "75000.00");
        KafkaSender.send(TOPIC, Orders.created(order));
        OrderView view = OrdersApi.awaitOrder(order.number());
        assertThat(view).isNotNull();

        CustomerOrder stored = null;
        for (int attempt = 0; attempt < 30 && stored == null; attempt++) {
            stored = repository.findOne(CustomerOrder.class, "number", order.number());
            if (stored == null) {
                sleep();
            }
        }

        assertThat(stored).isNotNull();
        assertThat(stored.getStatus()).isEqualTo(view.status()).isEqualTo(OrderStore.STATUS_REVIEW);
    }

    private void sleep() {
        try {
            Thread.sleep(300);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
