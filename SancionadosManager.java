import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.File;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

public class SancionadosManager {
    private static final String SANCIONADOS_FILE = "postulaciones_sancionados.json";
    private static final ObjectMapper mapper = new ObjectMapper();
    private static Map<String, Instant> sancionados = load();

    private static Map<String, Instant> load() {
        try {
            File file = new File(SANCIONADOS_FILE);
            if (!file.exists()) return new HashMap<>();
            Map<String, String> raw = mapper.readValue(file, Map.class);
            Map<String, Instant> result = new HashMap<>();
            for (var e : raw.entrySet()) result.put(e.getKey(), Instant.parse(e.getValue()));
            return result;
        } catch (Exception e) { e.printStackTrace(); return new HashMap<>(); }
    }

    public static void sancionar(String userId, int dias) {
        sancionados.put(userId, Instant.now().plusSeconds(dias * 86400L));
        save();
    }

    public static boolean estaSancionado(String userId) {
        if (!sancionados.containsKey(userId)) return false;
        if (Instant.now().isAfter(sancionados.get(userId))) {
            sancionados.remove(userId); save(); return false;
        }
        return true;
    }

    public static long diasRestantes(String userId) {
        if (!sancionados.containsKey(userId)) return 0;
        return (sancionados.get(userId).getEpochSecond() - Instant.now().getEpochSecond()) / 86400 + 1;
    }

    private static void save() {
        try {
            Map<String, String> toSave = new HashMap<>();
            for (var e : sancionados.entrySet()) toSave.put(e.getKey(), e.getValue().toString());
            mapper.writeValue(new File(SANCIONADOS_FILE), toSave);
        } catch (Exception e) { e.printStackTrace(); }
    }
}