package orders.stub;

import orders.config.AppConfig;
import org.apache.sshd.server.SshServer;
import org.apache.sshd.server.keyprovider.SimpleGeneratorHostKeyProvider;
import org.apache.sshd.sftp.server.SftpSubsystemFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;

/**
 * Локальный SFTP-сервер вместо файлового обмена со складом.
 * Корень — каталог проекта, поэтому по SFTP видны папки ShipmentIn и ShipmentOut.
 */
public final class SftpServer {

    public static final int PORT = 2223;
    public static final String USER = "orders";

    /** Куда склад кладёт накладные. */
    public static final Path SHIPMENT_IN = Path.of("ShipmentIn");
    /** Откуда забираются выгруженные файлы. */
    public static final Path SHIPMENT_OUT = Path.of("ShipmentOut");

    private static final Path HOST_KEY = Path.of("certs", "sftp-hostkey.ser");

    private static SshServer server;

    private SftpServer() {
    }

    public static synchronized void start() {
        if (server != null && server.isOpen()) {
            return;
        }
        try {
            Files.createDirectories(SHIPMENT_IN);
            Files.createDirectories(SHIPMENT_OUT);
            Files.createDirectories(HOST_KEY.getParent());

            String expected = AppConfig.get().getSftp().plainPassword();

            SshServer sshd = SshServer.setUpDefaultServer();
            sshd.setHost("localhost");
            sshd.setPort(PORT);
            sshd.setKeyPairProvider(new SimpleGeneratorHostKeyProvider(HOST_KEY));
            sshd.setPasswordAuthenticator((user, password, session) ->
                    USER.equals(user) && expected.equals(password));
            sshd.setSubsystemFactories(Collections.singletonList(new SftpSubsystemFactory()));
            sshd.start();

            server = sshd;
            System.out.println("SFTP слушает localhost:" + PORT + ", корень " + Path.of("").toAbsolutePath());
        } catch (IOException e) {
            throw new IllegalStateException("Не удалось поднять локальный SFTP-сервер", e);
        }
    }

    public static synchronized void stop() {
        if (server != null) {
            try {
                server.stop(true);
            } catch (IOException ignored) {
                // остановка стенда, дальше всё равно завершаемся
            }
            server = null;
        }
    }
}
