package orders.db;

import orders.config.AppConfig;
import orders.config.DbConfig;
import orders.model.Customer;
import orders.model.CustomerOrder;
import orders.model.OrderLine;
import orders.model.Shipment;
import orders.model.ShipmentLine;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;

import java.util.List;

/**
 * Доступ к единственной базе стенда. Все сущности живут в одной базе orders_demo,
 * разложены по схемам shop и warehouse — схема указана в @Table каждой сущности.
 *
 * Методов ровно столько, сколько нужно проверкам: сохранить, найти, перечислить, удалить.
 */
public final class Repository {

    private static final SessionFactory FACTORY = build();

    private static SessionFactory build() {
        DbConfig db = AppConfig.get().getDb();
        try {
            return new Configuration()
                    .setProperty("hibernate.connection.driver_class", "org.postgresql.Driver")
                    .setProperty("hibernate.connection.url", db.url())
                    .setProperty("hibernate.connection.username", db.username())
                    .setProperty("hibernate.connection.password", db.password())
                    // диалект Hibernate определяет сам по драйверу, явное указание он же и ругает
                    .setProperty("hibernate.hbm2ddl.auto", "none")
                    .setProperty("hibernate.show_sql", "false")
                    .addAnnotatedClass(Customer.class)
                    .addAnnotatedClass(CustomerOrder.class)
                    .addAnnotatedClass(OrderLine.class)
                    .addAnnotatedClass(Shipment.class)
                    .addAnnotatedClass(ShipmentLine.class)
                    .buildSessionFactory();
        } catch (Throwable ex) {
            // исключение в статическом инициализаторе легко потерять, поэтому пишем его сами
            System.err.println("Не удалось подключиться к базе. URL: " + db.url()
                    + ", пользователь: " + db.username() + ". " + ex);
            throw new ExceptionInInitializerError(ex);
        }
    }

    /** Сохранить или обновить. */
    public <T> void save(T entity) {
        try (Session session = FACTORY.openSession()) {
            session.beginTransaction();
            session.merge(entity);
            session.getTransaction().commit();
        }
    }

    /** По первичному ключу. */
    public <T> T byId(Class<T> type, Object id) {
        try (Session session = FACTORY.openSession()) {
            return session.get(type, id);
        }
    }

    /** Первая запись, у которой поле равно значению, либо null. */
    public <T> T findOne(Class<T> type, String field, Object value) {
        List<T> found = findAll(type, field, value);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Все записи, у которых поле равно значению. */
    public <T> List<T> findAll(Class<T> type, String field, Object value) {
        try (Session session = FACTORY.openSession()) {
            return session.createQuery(
                            "from " + type.getSimpleName() + " where " + field + " = :value", type)
                    .setParameter("value", value)
                    .getResultList();
        }
    }

    public <T> List<T> all(Class<T> type) {
        try (Session session = FACTORY.openSession()) {
            return session.createQuery("from " + type.getSimpleName(), type).getResultList();
        }
    }

    public <T> void delete(T entity) {
        try (Session session = FACTORY.openSession()) {
            session.beginTransaction();
            session.remove(session.contains(entity) ? entity : session.merge(entity));
            session.getTransaction().commit();
        }
    }

    /** Очистка таблицы между прогонами: тестовые данные не должны накапливаться. */
    public int truncate(String qualifiedTable) {
        try (Session session = FACTORY.openSession()) {
            session.beginTransaction();
            int rows = session.createNativeMutationQuery("DELETE FROM " + qualifiedTable).executeUpdate();
            session.getTransaction().commit();
            return rows;
        }
    }
}
