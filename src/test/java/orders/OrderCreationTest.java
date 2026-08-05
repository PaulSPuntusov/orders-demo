package orders;

import io.qameta.allure.Allure;
import io.qameta.allure.Description;
import io.qameta.allure.Feature;
import orders.message.OrderEvent;
import orders.message.OrderView;
import orders.model.CustomerOrder;
import orders.model.OrderLine;
import orders.stub.OrderStore;
import orders.support.KafkaSender;
import orders.support.Orders;
import orders.support.OrdersApi;
import org.testng.annotations.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Заказ из Kafka: заглушка отдаёт его по REST и заводит в базе. */
@Feature("Создание заказа")
public class OrderCreationTest extends BaseTest {

    private static final String TOPIC = "orders.created";

    @Test
    @Description("Заказ доходит до REST с данными покупателя из справочника")
    public void orderIsEnrichedWithCustomer() {
        OrderEvent.Order order = Orders.order(Orders.nextNumber(), Orders.CUSTOMER_MOSCOW, "3100.00");
        KafkaSender.send(TOPIC, Orders.created(order));
        Allure.addAttachment("Отправлен заказ", order.number());

        OrderView view = OrdersApi.awaitOrder(order.number());

        assertThat(view).as("заглушка не отдала заказ %s", order.number()).isNotNull();
        assertThat(view.number()).isEqualTo(order.number());
        assertThat(view.customerId()).isEqualTo(Orders.CUSTOMER_MOSCOW);
        assertThat(view.customer().name()).isEqualTo("Иванова Мария");
        assertThat(view.customer().city()).isEqualTo("Москва");
    }

    @Test
    @Description("Позиции заказа доходят без потерь")
    public void orderLinesArePreserved() {
        OrderEvent.Order order = Orders.order(Orders.nextNumber(), Orders.CUSTOMER_KAZAN, "1650.00");
        KafkaSender.send(TOPIC, Orders.created(order));

        OrderView view = OrdersApi.awaitOrder(order.number());

        assertThat(view).isNotNull();
        assertThat(view.lines()).hasSize(2);
        assertThat(view.lines().get(0).sku()).isEqualTo("SKU-01");
        assertThat(view.lines().get(0).quantity()).isEqualTo(2);
        assertThat(view.lines().get(1).title()).isEqualTo("Чайник заварочный");
    }

    @Test
    @Description("Заказ заводится в базе вместе с позициями")
    public void orderIsStoredInDatabase() {
        OrderEvent.Order order = Orders.order(Orders.nextNumber(), Orders.CUSTOMER_MOSCOW, "2400.00");
        KafkaSender.send(TOPIC, Orders.created(order));
        OrdersApi.awaitOrder(order.number());

        CustomerOrder stored = awaitStored(order.number());
        assertThat(stored).as("заказ %s не появился в shop.orders", order.number()).isNotNull();
        assertThat(stored.getCustomerId()).isEqualTo(Orders.CUSTOMER_MOSCOW);
        assertThat(stored.getAmount()).isEqualByComparingTo("2400.00");

        List<OrderLine> lines = repository.findAll(OrderLine.class, "number", order.number());
        assertThat(lines).hasSize(2);
    }

    @Test
    @Description("Неизвестный покупатель не роняет обработку, а помечается в ответе")
    public void unknownCustomerIsMarked() {
        OrderEvent.Order order = Orders.order(Orders.nextNumber(), "C-9999", "990.00");
        KafkaSender.send(TOPIC, Orders.created(order));

        OrderView view = OrdersApi.awaitOrder(order.number());

        assertThat(view).isNotNull();
        assertThat(view.customer().name()).isEqualTo("не найден в справочнике");
        assertThat(view.status()).isEqualTo(OrderStore.STATUS_PAID);
    }

    /** Запись в базу идёт следом за REST, поэтому даём ей несколько попыток. */
    private CustomerOrder awaitStored(String number) {
        for (int attempt = 0; attempt < 30; attempt++) {
            CustomerOrder found = repository.findOne(CustomerOrder.class, "number", number);
            if (found != null) {
                return found;
            }
            try {
                Thread.sleep(300);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        return null;
    }
}
