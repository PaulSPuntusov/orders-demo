package orders.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;

/** Отгрузка, собранная заглушкой склада из накладной, пришедшей по SFTP. */
@Entity
@Table(name = "shipment", schema = "warehouse")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Shipment {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "shipment_id_gen")
    @SequenceGenerator(name = "shipment_id_gen", sequenceName = "warehouse.shipment_id_seq", allocationSize = 1)
    @Column(name = "shipment_id")
    private Long shipmentId;

    @Column(name = "number", nullable = false, length = 40)
    private String number;

    @Column(name = "order_number", nullable = false, length = 40)
    private String orderNumber;

    @Column(name = "carrier", nullable = false, length = 40)
    private String carrier;

    @Column(name = "shipped_on", nullable = false)
    private LocalDate shippedOn;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "loaded_at", nullable = false)
    private Instant loadedAt;
}
