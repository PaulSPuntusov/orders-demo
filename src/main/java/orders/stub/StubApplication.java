package orders.stub;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;

import java.util.Map;

/**
 * Заглушка внешних систем: слушает топики Kafka и отдаёт заказы по REST.
 * Запускается из тестов через {@link #start()} либо самостоятельно через main.
 */
@SpringBootApplication(exclude = DataSourceAutoConfiguration.class)
public class StubApplication {

    public static final int PORT = 8081;

    private static ConfigurableApplicationContext context;

    public static void main(String[] args) {
        start();
    }

    /** Поднимает заглушку, если она ещё не запущена. Повторный вызов безопасен. */
    public static synchronized ConfigurableApplicationContext start() {
        if (context != null && context.isActive()) {
            return context;
        }
        SpringApplication application = new SpringApplication(StubApplication.class);
        application.setDefaultProperties(Map.of(
                "server.port", String.valueOf(PORT),
                // application.yml — конфигурация стенда в своём формате, Spring её читать не должен
                "spring.config.name", "stub",
                "spring.main.banner-mode", "off",
                "logging.level.root", "WARN"
        ));
        context = application.run();
        return context;
    }

    public static synchronized void stop() {
        if (context != null) {
            context.close();
            context = null;
        }
    }

    @Bean
    public OrderStore orderStore() {
        return new OrderStore();
    }

    @Bean(destroyMethod = "close")
    public OrderListener orderListener(OrderStore store) {
        OrderListener listener = new OrderListener(store);
        listener.start();
        return listener;
    }
}
