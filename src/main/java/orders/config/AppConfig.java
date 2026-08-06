package orders.config;

import lombok.Getter;
import org.yaml.snakeyaml.Yaml;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Конфигурация стенда из application.yml. Разбирается один раз за прогон.
 * Значения вида ${ENV_VAR} берутся из переменных окружения, а если там их нет —
 * из файла .env в корне проекта. Приоритет у окружения: в CI значения приходят
 * из секретов, и файл не должен их перебивать.
 */
@Getter
public final class AppConfig {

    private static final String RESOURCE = "application.yml";
    private static final Path FILE = Path.of("src", "main", "resources", RESOURCE);
    private static final Pattern PLACEHOLDER = Pattern.compile("\\$\\{([A-Za-z_][A-Za-z0-9_]*)}");

    private static volatile AppConfig instance;

    private final DbConfig db;
    private final KafkaConfig kafka;
    private final SftpConfig sftp;

    private AppConfig(Map<String, Object> root) {
        db = new DbConfig(
                str(root, "db", "url"),
                str(root, "db", "username"),
                str(root, "db", "password"));
        kafka = new KafkaConfig(
                str(root, "kafka", "bootstrap-servers"),
                str(root, "kafka", "security-protocol"),
                str(root, "kafka", "trust-store-location"),
                str(root, "kafka", "trust-store-password"),
                str(root, "kafka", "key-store-location"),
                str(root, "kafka", "key-store-password"),
                str(root, "kafka", "key-password"));
        sftp = new SftpConfig(
                str(root, "sftp", "host"),
                str(root, "sftp", "password"));
        require();
    }

    public static AppConfig get() {
        AppConfig local = instance;
        if (local == null) {
            synchronized (AppConfig.class) {
                local = instance;
                if (local == null) {
                    local = new AppConfig(load());
                    instance = local;
                }
            }
        }
        return local;
    }

    private static Map<String, Object> load() {
        try (InputStream is = open()) {
            return new Yaml().load(is);
        } catch (IOException e) {
            throw new IllegalStateException("Не удалось прочитать " + RESOURCE, e);
        }
    }

    /** Из classpath, а при запуске из исходников — из src/main/resources. */
    private static InputStream open() throws IOException {
        InputStream fromClasspath = AppConfig.class.getClassLoader().getResourceAsStream(RESOURCE);
        if (fromClasspath != null) {
            return fromClasspath;
        }
        if (Files.exists(FILE)) {
            return new FileInputStream(FILE.toFile());
        }
        throw new IOException("Не найден " + RESOURCE + " ни в classpath, ни в " + FILE.toAbsolutePath());
    }

    @SuppressWarnings("unchecked")
    private String str(Map<String, Object> root, String section, String key) {
        Object node = root.get(section);
        if (node == null) {
            throw new IllegalStateException("В " + RESOURCE + " нет секции '" + section + "'");
        }
        Object value = ((Map<String, Object>) node).get(key);
        return value == null ? null : resolve(String.valueOf(value));
    }

    /**
     * Подстановка ${VAR}. Ненайденное значение остаётся плейсхолдером —
     * его поймает проверка ниже и назовёт по имени.
     */
    private String resolve(String value) {
        Matcher matcher = PLACEHOLDER.matcher(value);
        StringBuilder result = new StringBuilder();
        while (matcher.find()) {
            String name = matcher.group(1);
            String found = System.getenv(name);
            if (found == null) {
                found = DotEnv.get(name);
            }
            matcher.appendReplacement(result, Matcher.quoteReplacement(found == null ? matcher.group() : found));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    /**
     * Забытая переменная окружения — самая частая причина странных падений на старте,
     * поэтому проверяем всё сразу и говорим, чего именно не хватает.
     */
    private void require() {
        StringBuilder missing = new StringBuilder();
        check(missing, "db.url", db.url());
        check(missing, "db.username", db.username());
        check(missing, "db.password", db.password());
        check(missing, "kafka.bootstrap-servers", kafka.bootstrapServers());
        check(missing, "sftp.password", sftp.password());
        if (!missing.isEmpty()) {
            throw new IllegalStateException("Не заданы значения конфигурации:" + missing
                    + ". Скопируйте .env.example в .env или задайте переменные окружения");
        }
    }

    private void check(StringBuilder missing, String name, String value) {
        if (value == null || value.isBlank() || value.startsWith("${")) {
            missing.append(' ').append(name);
        }
    }
}
