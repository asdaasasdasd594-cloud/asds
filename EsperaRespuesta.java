import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import java.util.HashMap;
import java.util.function.Consumer;

// Esta clase gestiona la espera de cada respuesta privada del usuario
public class EsperaRespuesta {
    private static final HashMap<String, Consumer<MessageReceivedEvent>> listeners = new HashMap<>();

    public static void add(String userId, Consumer<MessageReceivedEvent> callback) {
        listeners.put(userId, callback);
    }

    // Llama a este método en tu listener global de mensajes privados
    public static void handle(MessageReceivedEvent event) {
        if (!event.isFromGuild() && listeners.containsKey(event.getAuthor().getId())) {
            listeners.remove(event.getAuthor().getId()).accept(event);
        }
    }
}