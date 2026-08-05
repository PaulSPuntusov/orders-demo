package orders;

import io.qameta.allure.Description;
import io.qameta.allure.Feature;
import orders.message.OrderEvent;
import orders.message.OrderView;
import orders.stub.OrderStore;
import orders.support.KafkaSender;
import orders.support.Orders;
import orders.support.OrdersApi;
import org.testng.annotations.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Пакет заказов одним сообщением: проверяем, что разбирается каждый. */
@Feature("Пакетная загрузка")
public class BulkOrdersTest extends BaseTest {

    private static final String TOPIC = "orders.bulk";

    @Test
    @Description("Все заказы из пакета доходят до REST")
    public void everyOrderFromBulkArrives() {
        List<OrderEvent.Order> batch = List.of(
                Orders.order(Orders.nextNumber(), Orders.CUSTOMER_MOSCOW, "1200.00"),
                Orders.order(Orders.nextNumber(), Orders.CUSTOMER_KAZAN, "2300.00"),
                Orders.order(Orders.nextNumber(), Orders.CUSTOMER_MOSCOW, "3400.00"));

        KafkaSender.send(TOPIC, Orders.bulk(batch));

        for (OrderEvent.Order order : batch) {
            OrderView view = OrdersApi.awaitOrder(order.number());
            assertThat(view).as("заказ %s из пакета не дошёл", order.number()).isNotNull();
            assertThat(view.amount()).isEqualByComparingTo(order.amount());
        }
    }

    @Test
    @Description("Порог применяется к каждому заказу пакета отдельно")
    public void thresholdIsAppliedPerOrder() {
        OrderEvent.Order cheap = Orders.order(Orders.nextNumber(), Orders.CUSTOMER_MOSCOW, "500.00");
        OrderEvent.Order expensive = Orders.order(Orders.nextNumber(), Orders.CUSTOMER_MOSCOW, "500000.00");

        KafkaSender.send(TOPIC, Orders.bulk(List.of(cheap, expensive)));

        assertThat(OrdersApi.awaitOrder(cheap.number()).status()).isEqualTo(OrderStore.STATUS_PAID);
        assertThat(OrdersApi.awaitOrder(expensive.number()).status()).isEqualTo(OrderStore.STATUS_REVIEW);
    }

    @Test
    @Description("Фильтр по статусу возвращает только заказы на ручной проверке")
    public void statusFilterReturnsOnlyReview() {
        OrderEvent.Order expensive = Orders.order(Orders.nextNumber(), Orders.CUSTOMER_KAZAN, "700000.00");
        KafkaSender.send(TOPIC, Orders.bulk(List.of(expensive)));
        OrdersApi.awaitOrder(expensive.number());

        List<OrderView> review = OrdersApi.ordersByStatus(OrderStore.STATUS_REVIEW);

        assertThat(review).isNotEmpty();
        assertThat(review).allMatch(order -> OrderStore.STATUS_REVIEW.equals(order.status()));
        assertThat(review).anyMatch(order -> expensive.number().equals(order.number()));
    }
}
