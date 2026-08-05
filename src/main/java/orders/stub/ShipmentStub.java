package orders.stub;

import orders.db.Repository;
import orders.model.Shipment;
import orders.model.ShipmentLine;

import java.io.File;
import java.nio.file.Path;
import java.nio.file.StandardWatchEventKinds;
import java.nio.file.WatchEvent;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Заглушка склада: следит за папкой ShipmentIn и на каждую появившуюся накладную
 * заводит отгрузку с позициями в схеме warehouse.
 */
public final class ShipmentStub {

    public static final String STATUS_LOADED = "LOADED";

    private static final AtomicBoolean RUNNING = new AtomicBoolean(false);
    private static final Repository REPOSITORY = new Repository();
    private static Thread thread;

    private ShipmentStub() {
    }

    public static void start() {
        if (!RUNNING.compareAndSet(false, true)) {
            return;
        }
        thread = new Thread(ShipmentStub::watch, "shipment-stub");
        thread.setDaemon(true);
        thread.start();
    }

    public static void stop() {
        RUNNING.set(false);
        if (thread != null) {
            thread.interrupt();
        }
    }

    private static void watch() {
        try (WatchService service = SftpServer.SHIPMENT_IN.getFileSystem().newWatchService()) {
            SftpServer.SHIPMENT_IN.register(service, StandardWatchEventKinds.ENTRY_CREATE);
            System.out.println("Заглушка склада следит за " + SftpServer.SHIPMENT_IN.toAbsolutePath());
            while (RUNNING.get()) {
                WatchKey key = service.take();
                for (WatchEvent<?> event : key.pollEvents()) {
                    Path name = (Path) event.context();
                    if (name.toString().toLowerCase().endsWith(".xml")) {
                        load(SftpServer.SHIPMENT_IN.resolve(name));
                    }
                }
                key.reset();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            if (RUNNING.get()) {
                System.err.println("Заглушка склада остановлена: " + e.getMessage());
            }
        }
    }

    private static void load(Path file) {
        try {
            // файл мог быть ещё не дописан к моменту события
            Thread.sleep(200);
            Invoice invoice = InvoiceParser.parse(new File(file.toString()));

            Shipment shipment = Shipment.builder()
                    .number(invoice.number())
                    .orderNumber(invoice.orderNumber())
                    .carrier(invoice.carrier())
                    .shippedOn(invoice.shippedOn())
                    .status(STATUS_LOADED)
                    .loadedAt(Instant.now())
                    .build();
            REPOSITORY.save(shipment);

            Shipment saved = REPOSITORY.findOne(Shipment.class, "number", invoice.number());
            for (Invoice.Line line : invoice.lines()) {
                REPOSITORY.save(ShipmentLine.builder()
                        .shipmentId(saved.getShipmentId())
                        .sku(line.sku())
                        .quantity(line.quantity())
                        .build());
            }
            System.out.println("Загружена накладная " + invoice.number()
                    + " по заказу " + invoice.orderNumber() + ", позиций: " + invoice.lines().size());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            System.err.println("Не загрузили накладную " + file.getFileName() + ": " + e.getMessage());
        }
    }
}
