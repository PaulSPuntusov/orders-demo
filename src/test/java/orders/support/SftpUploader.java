package orders.support;

import orders.config.AppConfig;
import orders.stub.SftpServer;
import org.apache.sshd.client.SshClient;
import org.apache.sshd.client.session.ClientSession;
import org.apache.sshd.common.SshConstants;
import org.apache.sshd.sftp.client.SftpClient;
import org.apache.sshd.sftp.client.SftpClientFactory;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * Кладёт накладную на локальный SFTP — тот путь, которым в бою пользуется склад.
 * Клиент из того же Apache MINA SSHD, что и сервер: обе стороны корректно закрывают сессию.
 */
public final class SftpUploader {

    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    /**
     * Клиент один на весь прогон. Поднимать его на каждую загрузку нельзя:
     * остановка клиента гасит его nio-потоки и гонится с досылкой последних пакетов,
     * а сервер видит это как обрыв соединения и пишет предупреждение в лог.
     */
    private static SshClient client;

    private SftpUploader() {
    }

    private static synchronized SshClient client() {
        if (client == null) {
            SshClient created = SshClient.setUpDefaultClient();
            // Сервер поднят этим же процессом на localhost, а ключ хоста генерируется
            // при первом запуске — проверять нечего. Свой верификатор вместо
            // AcceptAllServerKeyVerifier: тот пишет предупреждение на каждое соединение.
            created.setServerKeyVerifier((session, address, key) -> true);
            created.start();
            client = created;
        }
        return client;
    }

    /** Вызывается при остановке стенда, до того как гасится сам SFTP-сервер. */
    public static synchronized void shutdown() {
        if (client != null) {
            client.stop();
            client = null;
        }
    }

    public static void upload(String fileName, String content) {
        String host = AppConfig.get().getSftp().host();
        try (ClientSession session = client().connect(SftpServer.USER, host, SftpServer.PORT)
                .verify(TIMEOUT)
                .getSession()) {

            session.addPasswordIdentity(AppConfig.get().getSftp().plainPassword());
            session.auth().verify(TIMEOUT);

            String remote = SftpServer.SHIPMENT_IN.resolve(fileName).toString().replace('\\', '/');
            try (SftpClient sftp = SftpClientFactory.instance().createSftpClient(session);
                 OutputStream out = sftp.write(remote,
                         SftpClient.OpenMode.Create,
                         SftpClient.OpenMode.Write,
                         SftpClient.OpenMode.Truncate)) {
                out.write(content.getBytes(StandardCharsets.UTF_8));
            }

            // прощаемся по протоколу и дожидаемся, пока сессия действительно закроется:
            // без ожидания следующий шаг может дёрнуть сокет раньше времени
            session.disconnect(SshConstants.SSH2_DISCONNECT_BY_APPLICATION, "накладная загружена");
            session.close(false).await(TIMEOUT);
        } catch (Exception e) {
            throw new IllegalStateException("Не загрузили " + fileName + " по SFTP", e);
        }
    }

    /** Накладная в формате стенда. */
    public static String invoice(String number, String orderNumber, String carrier, String shippedOn) {
        return """
                <?xml version="1.0" encoding="UTF-8"?>
                <invoice>
                  <number>%s</number>
                  <orderNumber>%s</orderNumber>
                  <carrier>%s</carrier>
                  <shippedOn>%s</shippedOn>
                  <lines>
                    <line sku="SKU-01" quantity="2"/>
                    <line sku="SKU-02" quantity="1"/>
                  </lines>
                </invoice>
                """.formatted(number, orderNumber, carrier, shippedOn);
    }
}
