package orders.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import orders.config.AppConfig;
import orders.config.KafkaConfig;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.Producer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;

import java.util.Properties;

/** Отправка событий в Kafka. Продюсер один на прогон: пересоздавать его на каждое сообщение дорого. */
public final class KafkaSender {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static volatile Producer<String, String> producer;

    private KafkaSender() {
    }

    public static void send(String topic, Object event) {
        try {
            String json = MAPPER.writeValueAsString(event);
            producer().send(new ProducerRecord<>(topic, json)).get();
        } catch (Exception e) {
            throw new IllegalStateException("Не отправили сообщение в " + topic, e);
        }
    }

    private static Producer<String, String> producer() {
        Producer<String, String> local = producer;
        if (local == null) {
            synchronized (KafkaSender.class) {
                local = producer;
                if (local == null) {
                    local = new KafkaProducer<>(props());
                    producer = local;
                }
            }
        }
        return local;
    }

    private static Properties props() {
        KafkaConfig kafka = AppConfig.get().getKafka();
        Properties props = new Properties();
        props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.bootstrapServers());
        props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
        props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
        if (kafka.ssl()) {
            props.put("security.protocol", "SSL");
            props.put("ssl.truststore.location", kafka.trustStoreLocation());
            props.put("ssl.truststore.password", kafka.trustStorePassword());
            props.put("ssl.keystore.location", kafka.keyStoreLocation());
            props.put("ssl.keystore.password", kafka.keyStorePassword());
            props.put("ssl.key.password", kafka.keyPassword());
            props.put("ssl.endpoint.identification.algorithm", "");
        }
        return props;
    }
}
