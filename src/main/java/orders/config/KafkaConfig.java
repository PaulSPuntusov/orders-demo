package orders.config;

public record KafkaConfig(String bootstrapServers,
                          String securityProtocol,
                          String trustStoreLocation,
                          String trustStorePassword,
                          String keyStoreLocation,
                          String keyStorePassword,
                          String keyPassword) {

    public boolean ssl() {
        return "SSL".equalsIgnoreCase(securityProtocol);
    }
}
