package orders.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Значения из файла .env в корне проекта — чтобы стенд запускался без ручной
 * раскладки переменных окружения. Файл необязательный: нет его — значит, значения
 * придут из окружения.
 */
final class DotEnv {

    private static final Path FILE = Path.of(".env");

    private static Map<String, String> values;

    private DotEnv() {
    }

    static synchronized String get(String name) {
        if (values == null) {
            values = load();
        }
        return values.get(name);
    }

    private static Map<String, String> load() {
        Map<String, String> parsed = new HashMap<>();
        if (!Files.exists(FILE)) {
            return parsed;
        }
        try {
            List<String> lines = Files.readAllLines(FILE, StandardCharsets.UTF_8);
            for (String line : lines) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                    continue;
                }
                if (trimmed.startsWith("export ")) {
                    trimmed = trimmed.substring("export ".length()).trim();
                }
                int eq = trimmed.indexOf('=');
                if (eq <= 0) {
                    continue;
                }
                // делим по первому знаку равенства: в значении он тоже встречается,
                // например в конце строки base64
                String name = trimmed.substring(0, eq).trim();
                parsed.put(name, unquote(trimmed.substring(eq + 1).trim()));
            }
            System.out.println("Конфигурация дополнена значениями из " + FILE.toAbsolutePath());
        } catch (IOException e) {
            throw new IllegalStateException("Не удалось прочитать " + FILE.toAbsolutePath(), e);
        }
        return parsed;
    }

    /** Кавычки снимаем только парные: одиночная кавычка внутри значения — часть значения. */
    private static String unquote(String value) {
        if (value.length() >= 2
                && ((value.startsWith("\"") && value.endsWith("\""))
                || (value.startsWith("'") && value.endsWith("'")))) {
            return value.substring(1, value.length() - 1);
        }
        return value;
    }
}
