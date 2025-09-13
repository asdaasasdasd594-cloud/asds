import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.entities.PrivateChannel;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

public class EntrevistaManager {
    private static final Map<String, List<String>> plantillas = new HashMap<>();
    private static final Set<String> RESPUESTAS_INVALIDAS = Set.of(
        "si", "sí", "no", "nop", "nope", "yes", "nope.", "si.", "no.", "yep", "noo"
    );

    // Plantillas de preguntas (puedes extraerlas a una clase aparte si lo prefieres)
    static {
        plantillas.put("Desarrollador", Arrays.asList(
            "¿Qué lenguajes de programación dominas?",
            "¿Cuánto tiempo llevas desarrollando software?",
            "¿Has trabajado en proyectos de código abierto?",
            "¿Qué experiencia tienes con bots de Discord?",
            "¿Prefieres backend, frontend o fullstack? ¿Por qué?",
            "¿Qué frameworks y librerías usas con más frecuencia?",
            "¿Sabes utilizar sistemas de control de versiones? ¿Cuáles?",
            "¿Has implementado APIs REST? Describe tu experiencia.",
            "¿Conoces metodologías ágiles (Scrum, Kanban, etc)? ¿Cuál prefieres?",
            "¿Tienes experiencia con bases de datos? ¿Relacionales o NoSQL?",
            "¿Cómo gestionas los errores en tus aplicaciones?",
            "¿Has trabajado con integración y despliegue continuo?",
            "¿Qué editor o IDE prefieres para programar?",
            "¿Cómo aprendiste a programar?",
            "¿Qué proyecto personal destacarías?",
            "¿Has tenido que liderar equipos de desarrollo?",
            "¿Qué opinas de la documentación del código?",
            "¿Qué haces cuando te atascas en un problema técnico?",
            "¿Tienes experiencia en testing automático?",
            "¿Por qué quieres formar parte del equipo de desarrollo?"
        ));
        plantillas.put("Moderador", Arrays.asList(
            "¿Por qué te interesa ser moderador?",
            "¿Tienes experiencia moderando comunidades online?",
            "¿Qué harías si un usuario insulta a otro en público?",
            "¿Cómo actuarías ante un caso de spam?",
            "¿Qué herramientas de moderación conoces de Discord?",
            "¿Cuál es tu disponibilidad horaria?",
            "¿Cómo manejarías una pelea entre dos miembros del staff?",
            "¿Conoces y respetas las reglas del servidor?",
            "¿Qué harías si tu amigo rompe las reglas?",
            "¿Qué opinas sobre el uso del mute/baneo?",
            "¿Cómo actuarías ante una denuncia seria?",
            "¿Has sido sancionado alguna vez en Discord? ¿Por qué?",
            "¿Cómo mantienes la calma en situaciones tensas?",
            "¿Te resulta fácil trabajar en equipo?",
            "¿Has usado bots de moderación antes? ¿Cuáles?",
            "¿Qué harías si ves contenido NSFW en el servidor?",
            "¿Cómo actuarías ante una acusación falsa?",
            "¿Qué valores crees que debe tener un moderador?",
            "¿Cómo darías la bienvenida a un nuevo miembro?",
            "¿Por qué deberíamos elegirte como moderador?"
        ));
        plantillas.put("Staff", Arrays.asList(
            "¿Por qué quieres formar parte del staff?",
            "¿Cuál es tu experiencia en equipos de Discord?",
            "¿Te consideras responsable y por qué?",
            "¿Qué habilidades puedes aportar al staff?",
            "¿Cómo gestionas el tiempo y las responsabilidades?",
            "¿Prefieres trabajar solo o en equipo?",
            "¿Qué harías si no estás de acuerdo con una decisión del staff?",
            "¿Tienes experiencia organizando eventos?",
            "¿Cómo actuarías ante una situación de emergencia en el servidor?",
            "¿Cuál es tu disponibilidad semanal?",
            "¿Qué harías para mejorar la comunidad?",
            "¿Has sido staff en otros servidores?",
            "¿Cómo manejarías la crítica constructiva?",
            "¿Qué opinas de las reglas del servidor?",
            "¿Eres capaz de mantener la confidencialidad?",
            "¿Cómo gestionarías un conflicto interno?",
            "¿Tienes conocimientos técnicos? ¿Cuáles?",
            "¿Cómo motivarías a otros miembros del staff?",
            "¿Qué te diferencia de otros candidatos?",
            "¿Qué esperas aprender como staff?"
        ));
        plantillas.put("Diseñador", Arrays.asList(
            "¿Qué herramientas de diseño usas habitualmente?",
            "¿Tienes experiencia diseñando para comunidades online?",
            "¿Puedes mostrar tu portafolio o trabajos anteriores?",
            "¿Prefieres diseño digital o tradicional?",
            "¿Qué estilo artístico te representa?",
            "¿Has trabajado en branding o identidad visual?",
            "¿Qué formato prefieres para entregar tus trabajos?",
            "¿Tienes experiencia haciendo banners o logos?",
            "¿Cuánto tiempo llevas en el mundo del diseño?",
            "¿Has colaborado con otros diseñadores?",
            "¿Qué opinas del feedback sobre tu trabajo?",
            "¿Qué te motiva a diseñar?",
            "¿Cuánto tiempo dedicas semanalmente al diseño?",
            "¿Qué harías si el staff no aprueba alguna propuesta tuya?",
            "¿Has trabajado bajo presión de tiempo?",
            "¿Qué importancia tiene la originalidad para ti?",
            "¿Tienes experiencia en animación digital?",
            "¿Qué tipo de proyectos te entusiasman más?",
            "¿Por qué quieres ser diseñador en este servidor?",
            "¿Qué esperas aportar visualmente a la comunidad?"
        ));
    }

    // Inicia la entrevista según la categoría
    public static void iniciarEntrevista(User user, String categoria) {
        List<String> preguntas = plantillas.getOrDefault(categoria, Collections.emptyList());
        if (preguntas.isEmpty()) {
            user.openPrivateChannel().queue(channel ->
                channel.sendMessage("No hay plantilla de preguntas definida para esta categoría. Contacta a un administrador.").queue()
            );
            return;
        }
        enviarPregunta(user, preguntas, 0, new ArrayList<>());
    }

    // Recursivo: envía la pregunta, espera respuesta válida, recopila respuestas
    private static void enviarPregunta(User user, List<String> preguntas, int idx, List<String> respuestas) {
        if (idx >= preguntas.size()) {
            // Entrevista terminada
            user.openPrivateChannel().queue(channel -> {
                StringBuilder resumen = new StringBuilder("¡Gracias por completar la entrevista!\nResumen de tus respuestas:\n");
                for (int i = 0; i < preguntas.size(); i++) {
                    resumen.append("**").append(preguntas.get(i)).append("**\n")
                           .append(respuestas.get(i)).append("\n\n");
                }
                channel.sendMessage(resumen.toString()).queue();
            });
            return;
        }
        user.openPrivateChannel().queue(channel -> {
            channel.sendMessage("Pregunta " + (idx + 1) + " de " + preguntas.size() + ":\n" + preguntas.get(idx)).queue();
            // Esperar respuesta del usuario (en tu listener de mensajes privados)
            EsperaRespuesta.add(user.getId(), event -> procesarRespuesta(event, preguntas.get(idx), preguntas, idx, respuestas));
        });
    }

    // Valida la respuesta y repite la pregunta si es inválida
    public static void procesarRespuesta(MessageReceivedEvent event, String pregunta, List<String> preguntas, int idx, List<String> respuestas) {
        String raw = event.getMessage().getContentRaw().trim();
        String respuesta = raw.toLowerCase();

        // Si es respuesta corta/no argumentada o solo sí/no
        if (RESPUESTAS_INVALIDAS.contains(respuesta) || raw.split("\\s+").length < 4) {
            // Borra el mensaje si es posible (en MD)
            event.getMessage().delete().queue();
            event.getChannel().sendMessage(event.getAuthor().getName() + " debes de añadir más argumento a tu respuesta.").queue(msg -> {
                msg.delete().queueAfter(5, TimeUnit.SECONDS);
            });
            event.getChannel().sendMessage("Por favor responde de forma más detallada:\n" + pregunta).queue();
            // Volver a esperar la respuesta para la misma pregunta
            EsperaRespuesta.add(event.getAuthor().getId(), evt -> procesarRespuesta(evt, pregunta, preguntas, idx, respuestas));
            return;
        }

        // Si la respuesta es válida, la añadimos y avanzamos
        respuestas.add(raw);
        enviarPregunta(event.getAuthor(), preguntas, idx + 1, respuestas);
    }
}