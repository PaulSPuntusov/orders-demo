package orders.config;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

public record SftpConfig(String host, String password) {

    /** В конфиге пароль лежит в base64, чтобы не мозолил глаза в открытом виде. */
    public String plainPassword() {
        return new String(Base64.getDecoder().decode(password), StandardCharsets.UTF_8);
    }
}
