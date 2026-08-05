package orders;

import io.qameta.allure.Allure;
import io.qameta.allure.Description;
import io.qameta.allure.Feature;
import orders.model.Shipment;
import orders.model.ShipmentLine;
import orders.stub.ShipmentStub;
import orders.support.Orders;
import orders.support.SftpUploader;
import org.testng.annotations.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Файловый обмен: накладная кладётся по SFTP, заглушка склада заводит отгрузку. */
@Feature("Накладные по SFTP")
public class ShipmentTest extends BaseTest {

    @Test
    @Description("Накладная из ShipmentIn превращается в отгрузку с позициями")
    public void invoiceBecomesShipment() {
        String orderNumber = Orders.nextNumber();
        String shipmentNumber = "SHP-" + System.currentTimeMillis();
        LocalDate shippedOn = LocalDate.now();

        String xml = SftpUploader.invoice(shipmentNumber, orderNumber, "CityExpress", shippedOn.toString());
        Allure.addAttachment("Накладная", "text/xml", xml, ".xml");
        SftpUploader.upload(shipmentNumber + ".xml", xml);

        Shipment shipment = awaitShipment(shipmentNumber);

        assertThat(shipment).as("отгрузка %s не появилась", shipmentNumber).isNotNull();
        assertThat(shipment.getOrderNumber()).isEqualTo(orderNumber);
        assertThat(shipment.getCarrier()).isEqualTo("CityExpress");
        assertThat(shipment.getShippedOn()).isEqualTo(shippedOn);
        assertThat(shipment.getStatus()).isEqualTo(ShipmentStub.STATUS_LOADED);

        List<ShipmentLine> lines = repository.findAll(ShipmentLine.class, "shipmentId", shipment.getShipmentId());
        assertThat(lines).hasSize(2);
        assertThat(lines).extracting(ShipmentLine::getSku).containsExactlyInAnyOrder("SKU-01", "SKU-02");
        assertThat(lines).extracting(ShipmentLine::getQuantity).containsExactlyInAnyOrder(2, 1);
    }

    @Test
    @Description("Две накладные по одному заказу создают две отгрузки")
    public void twoInvoicesCreateTwoShipments() {
        String orderNumber = Orders.nextNumber();
        String first = "SHP-" + System.currentTimeMillis() + "-A";
        String second = "SHP-" + System.currentTimeMillis() + "-B";

        SftpUploader.upload(first + ".xml",
                SftpUploader.invoice(first, orderNumber, "CityExpress", LocalDate.now().toString()));
        SftpUploader.upload(second + ".xml",
                SftpUploader.invoice(second, orderNumber, "PostLine", LocalDate.now().toString()));

        assertThat(awaitShipment(first)).isNotNull();
        assertThat(awaitShipment(second)).isNotNull();

        List<Shipment> byOrder = repository.findAll(Shipment.class, "orderNumber", orderNumber);
        assertThat(byOrder).hasSize(2);
        assertThat(byOrder).extracting(Shipment::getCarrier).containsExactlyInAnyOrder("CityExpress", "PostLine");
    }

    /** Файл обрабатывается фоновым потоком, поэтому опрашиваем базу. */
    private Shipment awaitShipment(String number) {
        for (int attempt = 0; attempt < 40; attempt++) {
            Shipment found = repository.findOne(Shipment.class, "number", number);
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
