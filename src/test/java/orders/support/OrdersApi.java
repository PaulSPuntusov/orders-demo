package orders.support;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.qameta.allure.Allure;
import orders.message.OrderView;
import orders.stub.StubApplication;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/** Клиент REST-заглушки. Сообщение доходит не мгновенно, поэтому запрос повторяется до таймаута. */
public final class OrdersApi {

    private static final String BASE = "http://localhost:" + StubApplication.PORT;
    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    private static final HttpClient CLIENT = HttpClient.newHttpClient();
    private static final ObjectMapper MAPPER = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    private OrdersApi() {
    }

    /** Ждёт появления заказа у заглушки. Возвращает null, если не дождались. */
    public static OrderView awaitOrder(String number) {
        String url = BASE + "/orders/" + number;
        Allure.addAttachment("Запрашиваем заказ", url);
        Instant deadline = Instant.now().plus(TIMEOUT);
        while (Instant.now().isBefore(deadline)) {
            HttpResponse<String> response = get(url);
            if (response.statusCode() == 200) {
                return read(response.body(), OrderView.class);
            }
            sleep();
        }
        return null;
    }

    /** Один запрос без ожидания: null, если заглушка заказа не знает. */
    public static OrderView orderOrNull(String number) {
        HttpResponse<String> response = get(BASE + "/orders/" + number);
        return response.statusCode() == 200 ? read(response.body(), OrderView.class) : null;
    }

    /** Ждёт, пока заказ не окажется в нужном статусе: оплата приходит вторым сообщением. */
    public static OrderView awaitStatus(String number, String status) {
        Instant deadline = Instant.now().plus(TIMEOUT);
        OrderView last = null;
        while (Instant.now().isBefore(deadline)) {
            last = awaitOrder(number);
            if (last != null && status.equals(last.status())) {
                return last;
            }
            sleep();
        }
        return last;
    }

    public static List<OrderView> ordersByStatus(String status) {
        HttpResponse<String> response = get(BASE + "/orders?status=" + status);
        try {
            return MAPPER.readValue(response.body(),
                    MAPPER.getTypeFactory().constructCollectionType(List.class, OrderView.class));
        } catch (Exception e) {
            throw new IllegalStateException("Не разобрали список заказов", e);
        }
    }

    public static String state() {
        return get(BASE + "/stub/state").body();
    }

    private static HttpResponse<String> get(String url) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url)).GET().build();
            return CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (Exception e) {
            throw new IllegalStateException("Запрос не выполнен: " + url, e);
        }
    }

    private static <T> T read(String body, Class<T> type) {
        try {
            return MAPPER.readValue(body, type);
        } catch (Exception e) {
            throw new IllegalStateException("Не разобрали ответ заглушки: " + body, e);
        }
    }

    private static void sleep() {
        try {
            Thread.sleep(500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
