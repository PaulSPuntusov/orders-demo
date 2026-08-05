package orders.stub;

import java.time.LocalDate;
import java.util.List;

/** Накладная склада: восемь полей, одно вложение. Формат придуман для стенда. */
public record Invoice(String number,
                      String orderNumber,
                      String carrier,
                      LocalDate shippedOn,
                      List<Line> lines) {

    public record Line(String sku, int quantity) {
    }
}
