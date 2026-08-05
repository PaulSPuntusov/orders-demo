package orders.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Заказ, заведённый заглушкой по сообщению из Kafka.
 * Класс назван CustomerOrder, потому что Order в HQL — служебное слово.
 */
@Entity
@Table(name = "orders", schema = "shop")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "order_id")
    private Long orderId;

    @Column(name = "number", nullable = false, length = 40)
    private String number;

    @Column(name = "customer_id", nullable = false, length = 20)
    private String customerId;

    @Column(name = "amount", nullable = false)
    private BigDecimal amount;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    /** Заполняется, когда оплата приходит отдельным сообщением. */
    @Column(name = "payment_id", length = 40)
    private String paymentId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
