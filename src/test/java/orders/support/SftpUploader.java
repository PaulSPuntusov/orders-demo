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

    private SftpUploader() {
    }

    public static void upload(String fileName, String content) {
        try (SshClient client = SshClient.setUpDefaultClient()) {
            // Сервер поднят этим же процессом на localhost, а ключ хоста генерируется
            // при первом запуске — проверять нечего. Свой верификатор вместо
            // AcceptAllServerKeyVerifier: тот пишет предупреждение на каждое соединение.
            client.setServerKeyVerifier((session, address, key) -> true);
            client.start();

            String host = AppConfig.get().getSftp().host();
            try (ClientSession session = client.connect(SftpServer.USER, host, SftpServer.PORT)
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

                // прощаемся по протоколу: без этого сервер видит обрыв сокета
                // и пишет в лог предупреждение об оборванной сессии
                session.disconnect(SshConstants.SSH2_DISCONNECT_BY_APPLICATION, "накладная загружена");
            }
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
