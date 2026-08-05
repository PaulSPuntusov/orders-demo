package orders.stub;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import orders.config.AppConfig;
import orders.config.KafkaConfig;
import orders.message.OrderEvent;
import orders.message.OrderView;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.errors.WakeupException;
import org.apache.kafka.common.serialization.StringDeserializer;

import java.time.Duration;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Слушатель топиков. Разбирает событие, кладёт заказ в {@link OrderStore}
 * и заводит его в базе через {@link OrderWriter}.
 */
public class OrderListener implements AutoCloseable {

    public static final List<String> TOPICS = List.of("orders.created", "orders.paid", "orders.bulk");

    private static final String GROUP_ID = "orders-stub";
    private static final long SHUTDOWN_TIMEOUT_MS = 5_000;

    private final ObjectMapper mapper = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    private final OrderStore store;
    private final OrderWriter writer = new OrderWriter();
    private final AtomicBoolean running = new AtomicBoolean(false);
    private Thread thread;
    /** Нужен, чтобы разбудить poll() из чужого потока: wakeup() — единственный потокобезопасный метод консьюмера. */
    private volatile KafkaConsumer<String, String> consumer;

    public OrderListener(OrderStore store) {
        this.store = store;
    }

    public void start() {
        if (!running.compareAndSet(false, true)) {
            return;
        }
        thread = new Thread(this::poll, "orders-stub-listener");
        thread.setDaemon(true);
        thread.start();
    }

    private void poll() {
        try (KafkaConsumer<String, String> current = new KafkaConsumer<>(consumerProps())) {
            consumer = current;
            current.subscribe(TOPICS);
            System.out.println("Заглушка слушает топики: " + TOPICS);
            while (running.get()) {
                try {
                    ConsumerRecords<String, String> records = current.poll(Duration.ofSeconds(1));
                    for (ConsumerRecord<String, String> record : records) {
                        handle(record);
                    }
                } catch (WakeupException stopping) {
                    break; // штатная остановка: close() разбудил poll()
                }
            }
            // выходим из блока с неприрванным потоком, поэтому close() успевает
            // закрыть fetch-сессии и корректно покинуть группу
        } catch (Exception e) {
            if (running.get()) {
                System.err.println("Слушатель остановлен из-за ошибки: " + e.getMessage());
            }
        } finally {
            consumer = null;
        }
    }

    private void handle(ConsumerRecord<String, String> record) {
        try {
            OrderEvent event = mapper.readValue(record.value(), OrderEvent.class);
            switch (String.valueOf(event.eventType())) {
                case OrderEvent.ORDER_CREATED -> accept(event.order());
                case OrderEvent.ORDERS_BULK -> {
                    if (event.orders() != null) {
                        event.orders().forEach(this::accept);
                    }
                }
                case OrderEvent.ORDER_PAID -> {
                    if (event.payment() != null) {
                        store.pay(event.payment());
                        writer.markPaid(event.payment());
                        System.out.println("Оплачен заказ " + event.payment().orderNumber());
                    }
                }
                default -> System.out.println("Событие без обработчика: " + event.eventType());
            }
        } catch (Exception e) {
            System.err.println("Не разобрали сообщение из " + record.topic() + ": " + e.getMessage());
        }
    }

    private void accept(OrderEvent.Order order) {
        if (order == null || order.number() == null) {
            System.out.println("Пропущен заказ без номера");
            return;
        }
        OrderView view = store.put(order);
        writer.write(order, view.status());
        System.out.println("Принят заказ " + order.number() + ", статус " + view.status());
    }

    private Properties consumerProps() {
        KafkaConfig kafka = AppConfig.get().getKafka();
        Properties props = new Properties();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.bootstrapServers());
        props.put(ConsumerConfig.GROUP_ID_CONFIG, GROUP_ID);
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        if (kafka.ssl()) {
            props.put("security.protocol", "SSL");
            props.put("ssl.truststore.location", kafka.trustStoreLocation());
            props.put("ssl.truststore.password", kafka.trustStorePassword());
            props.put("ssl.keystore.location", kafka.keyStoreLocation());
            props.put("ssl.keystore.password", kafka.keyStorePassword());
            props.put("ssl.key.password", kafka.keyPassword());
            // сертификат выписан на localhost, проверку имени хоста не включаем
            props.put("ssl.endpoint.identification.algorithm", "");
        }
        return props;
    }

    /**
     * Остановка через wakeup(), а не interrupt(): прерванный поток не может выполнить
     * сетевой обмен, которым сопровождается закрытие консьюмера, и падает с InterruptException.
     */
    @Override
    public void close() {
        if (!running.compareAndSet(true, false)) {
            return;
        }
        KafkaConsumer<String, String> current = consumer;
        if (current != null) {
            current.wakeup();
        }
        if (thread != null) {
            try {
                thread.join(SHUTDOWN_TIMEOUT_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
