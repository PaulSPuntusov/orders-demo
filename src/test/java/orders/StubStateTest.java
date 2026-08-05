package orders;

import io.qameta.allure.Description;
import io.qameta.allure.Feature;
import orders.support.OrdersApi;
import org.testng.annotations.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Смоук: заглушка поднята и рассказывает о своём состоянии. */
@Feature("Состояние стенда")
public class StubStateTest extends BaseTest {

    @Test
    @Description("Служебная ручка отдаёт список топиков и порог проверки")
    public void stateReportsTopicsAndThreshold() {
        String state = OrdersApi.state();

        assertThat(state).contains("orders.created");
        assertThat(state).contains("orders.paid");
        assertThat(state).contains("orders.bulk");
        assertThat(state).contains("reviewThreshold");
    }
}
