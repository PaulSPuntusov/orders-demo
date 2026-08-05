package orders.stub;

import orders.message.OrderView;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** REST заглушки: адрес заказа — /orders/{number}, список — /orders. */
@RestController
public class StubController {

    private final OrderStore store;

    public StubController(OrderStore store) {
        this.store = store;
    }

    /** Один заказ по номеру. 404, если сообщение ещё не дошло. */
    @GetMapping(value = "/orders/{number}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<OrderView> order(@PathVariable("number") String number) {
        OrderView order = store.get(number);
        return order == null ? ResponseEntity.notFound().build() : ResponseEntity.ok(order);
    }

    /** Все накопленные заказы, с необязательным фильтром по статусу. */
    @GetMapping(value = "/orders", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<OrderView>> orders(@RequestParam(value = "status", required = false) String status) {
        List<OrderView> found = store.all().stream()
                .filter(order -> status == null || status.equalsIgnoreCase(order.status()))
                .toList();
        return ResponseEntity.ok(found);
    }

    /** Служебная ручка для отладки: сколько заказов заглушка накопила. */
    @GetMapping(value = "/stub/state", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> state() {
        return ResponseEntity.ok(Map.of(
                "orders", store.size(),
                "topics", OrderListener.TOPICS,
                "reviewThreshold", OrderStore.REVIEW_THRESHOLD));
    }
}
