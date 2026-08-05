package orders;

import io.qameta.allure.Allure;
import orders.db.Repository;
import orders.model.Customer;
import orders.stub.ShipmentStub;
import orders.stub.SftpServer;
import orders.stub.StubApplication;
import orders.support.SftpUploader;
import org.testng.annotations.AfterSuite;
import org.testng.annotations.BeforeSuite;

/**
 * Общая подготовка прогона: поднимаются заглушки и заполняется справочник покупателей,
 * на который опираются проверки обогащения.
 */
public class BaseTest {

    protected static final Repository repository = new Repository();

    @BeforeSuite(alwaysRun = true)
    public void setUp() {
        startStubs();
        seedCustomers();
        clearOrders();
    }

    private void startStubs() {
        StubApplication.start();
        SftpServer.start();
        ShipmentStub.start();
        Allure.addAttachment("Заглушки подняты",
                "REST :" + StubApplication.PORT + ", SFTP :" + SftpServer.PORT);
    }

    /** Справочник покупателей: два синтетических клиента, больше проверкам не нужно. */
    private void seedCustomers() {
        repository.save(Customer.builder()
                .customerId("C-0001")
                .name("Иванова Мария")
                .email("m.ivanova@example.org")
                .city("Москва")
                .build());
        repository.save(Customer.builder()
                .customerId("C-0002")
                .name("Петров Сергей")
                .email("s.petrov@example.org")
                .city("Казань")
                .build());
    }

    /** Данные прошлого прогона мешают проверкам количества, поэтому чистим таблицы заказов. */
    private void clearOrders() {
        repository.truncate("shop.order_line");
        repository.truncate("shop.orders");
        repository.truncate("warehouse.shipment_line");
        repository.truncate("warehouse.shipment");
    }

    @AfterSuite(alwaysRun = true)
    public void tearDown() {
        // порядок важен: сначала уходят клиенты, потом гаснут серверы
        SftpUploader.shutdown();
        ShipmentStub.stop();
        SftpServer.stop();
        StubApplication.stop();
    }
}
