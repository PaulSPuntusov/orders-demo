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

/** Позиция отгрузки. */
@Entity
@Table(name = "shipment_line", schema = "warehouse")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ShipmentLine {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "shipment_line_id_gen")
    @SequenceGenerator(name = "shipment_line_id_gen", sequenceName = "warehouse.shipment_line_id_seq", allocationSize = 1)
    @Column(name = "line_id")
    private Long lineId;

    @Column(name = "shipment_id", nullable = false)
    private Long shipmentId;

    @Column(name = "sku", nullable = false, length = 20)
    private String sku;

    @Column(name = "quantity", nullable = false)
    private Integer quantity;
}
