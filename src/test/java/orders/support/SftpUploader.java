package orders.support;

import com.jcraft.jsch.ChannelSftp;
import com.jcraft.jsch.JSch;
import com.jcraft.jsch.Session;
import orders.config.AppConfig;
import orders.stub.SftpServer;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

/** Кладёт накладную на локальный SFTP — тот путь, которым в бою пользуется склад. */
public final class SftpUploader {

    private SftpUploader() {
    }

    public static void upload(String fileName, String content) {
        Session session = null;
        ChannelSftp channel = null;
        try {
            JSch jsch = new JSch();
            session = jsch.getSession(SftpServer.USER, AppConfig.get().getSftp().host(), SftpServer.PORT);
            session.setPassword(AppConfig.get().getSftp().plainPassword());
            session.setConfig("StrictHostKeyChecking", "no");
            session.connect(10_000);

            channel = (ChannelSftp) session.openChannel("sftp");
            channel.connect(10_000);
            channel.cd(SftpServer.SHIPMENT_IN.toString());
            channel.put(new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8)), fileName);
        } catch (Exception e) {
            throw new IllegalStateException("Не загрузили " + fileName + " по SFTP", e);
        } finally {
            if (channel != null) {
                channel.disconnect();
            }
            if (session != null) {
                session.disconnect();
            }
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
