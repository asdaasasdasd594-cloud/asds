import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import net.dv8tion.jda.api.*;
import net.dv8tion.jda.api.entities.*;
import net.dv8tion.jda.api.events.interaction.ModalInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.components.ActionRow;
import net.dv8tion.jda.api.interactions.components.buttons.Button;
import net.dv8tion.jda.api.interactions.components.text.TextInput;
import net.dv8tion.jda.api.interactions.components.text.TextInputStyle;
import net.dv8tion.jda.api.interactions.modals.Modal;
import net.dv8tion.jda.api.requests.GatewayIntent;
import net.dv8tion.jda.api.utils.messages.MessageCreateBuilder;
import net.dv8tion.jda.api.utils.messages.MessageCreateData;

import javax.annotation.Nonnull;
import java.awt.*;
import java.io.File;
import java.util.*;
import java.util.List;
import java.util.concurrent.TimeUnit;

public class PostulacionesBot extends ListenerAdapter {

    // ---- Persistencia ----
    private static final String BANEOS_FILE = "baneos_postulaciones.json";
    private static final String CANAL_FILE = "canal_postulaciones.json";
    private static final ObjectMapper mapper = new ObjectMapper();
    private static final Map<String, Long> baneados = cargarBaneos();
    private static long canalId = cargarCanal();

    // ---- Entrevistas activas ----
    private final Map<String, EntrevistaContexto> entrevistas = new HashMap<>();

    // ---- Plantillas ----
    private static final Map<String, List<String>> PLANTILLAS = PlantillasPreguntas.getPlantillas();
    private static final Set<String> RESPUESTAS_INVALIDAS = Set.of(
            "si", "sí", "no", "nope", "nop", "si.", "no.", "noo", "yep", "yes"
    );

    // ---- Main ----
    public static void main(String[] args) throws Exception {
        JDA jda = JDABuilder.createDefault("TU_TOKEN_AQUI",
                        GatewayIntent.MESSAGE_CONTENT,
                        GatewayIntent.GUILD_MESSAGES,
                        GatewayIntent.DIRECT_MESSAGES)
                .addEventListeners(new PostulacionesBot())
                .setActivity(Activity.playing("¡Postulaciones abiertas!"))
                .build();
        jda.awaitReady();
        System.out.println("Bot iniciado.");
    }

    @Override
    public void onMessageReceived(@Nonnull MessageReceivedEvent event) {
        // --- Comando !p ---
        if (event.isFromGuild() && !event.getAuthor().isBot() && event.getMessage().getContentRaw().equalsIgnoreCase("!p")) {
            Button postularBtn = Button.primary("postular_btn", "📝 Postularme");
            MessageEmbed embed = new net.dv8tion.jda.api.EmbedBuilder()
                    .setTitle("¡Bienvenido al sistema de postulaciones!")
                    .setDescription("""
                            ¿Te gustaría formar parte del equipo? Pulsa el botón para comenzar tu postulación.
                            > **IMPORTANTE:** Lee bien cada pregunta y responde con detalles. No se aceptan respuestas como 'sí' o 'no'.
                            """)
                    .setColor(new Color(52, 152, 219))
                    .build();
            event.getChannel().sendMessageEmbeds(embed).setActionRow(postularBtn).queue();
        }

        // --- Comando !pch ---
        if (event.isFromGuild() && !event.getAuthor().isBot() && event.getMessage().getContentRaw().startsWith("!pch")) {
            if (!event.getMember().hasPermission(Permission.MANAGE_CHANNEL)) {
                event.getChannel().sendMessage("🚫 No tienes permisos para usar este comando.").queue();
                return;
            }
            canalId = event.getChannel().getIdLong();
            guardarCanal(canalId);
            event.getChannel().sendMessage("✅ Este canal ha sido establecido para recibir las postulaciones completadas.").queue();
        }

        // --- Entrevistas (DM) ---
        if (!event.isFromGuild() && entrevistas.containsKey(event.getAuthor().getId())) {
            EntrevistaContexto ctx = entrevistas.get(event.getAuthor().getId());
            String respuesta = event.getMessage().getContentRaw().trim();
            String respuestaMin = respuesta.toLowerCase();
            if (RESPUESTAS_INVALIDAS.contains(respuestaMin) || respuesta.split("\\s+").length < 4) {
                event.getMessage().delete().queue();
                MessageEmbed aviso = new net.dv8tion.jda.api.EmbedBuilder()
                        .setTitle("¡Responde con más detalle!")
                        .setDescription(event.getAuthor().getName() + ", por favor añade más argumentos a tu respuesta.\n\n" +
                                "No se aceptan respuestas como 'sí', 'no' o similares. Intenta explicar tu postura o experiencia.")
                        .setColor(new Color(231, 76, 60))
                        .build();
                event.getChannel().sendMessageEmbeds(aviso)
                        .queue(msg -> msg.delete().queueAfter(8, TimeUnit.SECONDS));
                event.getChannel().sendMessage("Por favor responde de forma más detallada:\n" + ctx.preguntas.get(ctx.idx)).queue();
                return;
            }
            ctx.respuestas.add(respuesta);
            ctx.idx++;
            if (ctx.idx < ctx.preguntas.size()) {
                MessageEmbed pregunta = new net.dv8tion.jda.api.EmbedBuilder()
                        .setDescription("**Pregunta " + (ctx.idx + 1) + " de " + ctx.preguntas.size() + ":**\n" + ctx.preguntas.get(ctx.idx))
                        .setColor(new Color(46, 204, 113))
                        .build();
                event.getChannel().sendMessageEmbeds(pregunta).queue();
            } else {
                // Fin entrevista
                StringBuilder resumen = new StringBuilder();
                resumen.append("¡🎉 Gracias por completar la entrevista! Tu postulación será revisada por el staff.\n\n");
                for (int i = 0; i < ctx.preguntas.size(); i++) {
                    resumen.append("**").append(ctx.preguntas.get(i)).append("**\n")
                            .append(ctx.respuestas.get(i)).append("\n\n");
                }
                event.getChannel().sendMessageEmbeds(
                        new net.dv8tion.jda.api.EmbedBuilder()
                                .setTitle("Postulación completada")
                                .setDescription(resumen.toString())
                                .setColor(new Color(52, 152, 219))
                                .build()).queue();

                // Enviar al canal si está configurado
                if (canalId != 0) {
                    JDA jda = event.getJDA();
                    TextChannel canal = jda.getTextChannelById(canalId);
                    if (canal != null) {
                        canal.sendMessageEmbeds(new net.dv8tion.jda.api.EmbedBuilder()
                                .setTitle("📋 Nueva postulación recibida")
                                .setDescription("**Usuario:** " + event.getAuthor().getAsTag() + " (" + event.getAuthor().getId() + ")\n" +
                                        "**Categoría:** " + ctx.categoria + "\n\n" +
                                        "Respuestas:")
                                .setColor(new Color(155, 89, 182))
                                .build()).queue();

                        StringBuilder sb = new StringBuilder();
                        for (int i = 0; i < ctx.preguntas.size(); i++) {
                            sb.append("**").append(i + 1).append(". ").append(ctx.preguntas.get(i)).append("**\n")
                                    .append(ctx.respuestas.get(i)).append("\n\n");
                        }
                        canal.sendMessage(sb.toString()).queue();
                    }
                }
                entrevistas.remove(event.getAuthor().getId());
            }
        }
    }

    @Override
    public void onButtonInteraction(@Nonnull ButtonInteractionEvent event) {
        if (event.getButton().getId().equals("postular_btn")) {
            TextInput nombre = TextInput.create("nombre", "Nombre completo", TextInputStyle.SHORT)
                    .setPlaceholder("Ej: Juan Pérez")
                    .setMinLength(2)
                    .setMaxLength(50)
                    .setRequired(true)
                    .build();
            TextInput edad = TextInput.create("edad", "Edad", TextInputStyle.SHORT)
                    .setPlaceholder("Ej: 19")
                    .setRequired(true)
                    .setMinLength(1)
                    .setMaxLength(2)
                    .build();
            TextInput categoria = TextInput.create("categoria", "Categoría (Staff/Moderador/Desarrollador/Diseñador)", TextInputStyle.SHORT)
                    .setPlaceholder("Elige una: Staff, Moderador, Desarrollador, Diseñador")
                    .setRequired(true)
                    .setMinLength(4)
                    .setMaxLength(20)
                    .build();
            Modal modal = Modal.create("postulacion_modal", "Formulario de Postulación")
                    .addActionRows(
                            ActionRow.of(nombre),
                            ActionRow.of(edad),
                            ActionRow.of(categoria)
                    )
                    .build();
            event.replyModal(modal).queue();
        }
    }

    @Override
    public void onModalInteraction(@Nonnull ModalInteractionEvent event) {
        if (event.getModalId().equals("postulacion_modal")) {
            String nombre = event.getValue("nombre").getAsString().trim();
            String edadStr = event.getValue("edad").getAsString().trim();
            String categoria = event.getValue("categoria").getAsString().trim();
            int edad;
            try {
                edad = Integer.parseInt(edadStr);
            } catch (NumberFormatException e) {
                event.reply("Por favor, introduce una edad válida en números.").setEphemeral(true).queue();
                return;
            }
            List<String> validas = List.of("staff", "moderador", "desarrollador", "diseñador");
            String catLower = categoria.toLowerCase();
            if (!validas.contains(catLower)) {
                event.reply("Debes elegir una categoría válida: Staff, Moderador, Desarrollador o Diseñador.").setEphemeral(true).queue();
                return;
            }

            // Comprobar baneo por edad
            long ahora = System.currentTimeMillis();
            Long finBaneo = baneados.get(event.getUser().getId());
            if (finBaneo != null && finBaneo > ahora) {
                long diasRestantes = (finBaneo - ahora) / (1000 * 60 * 60 * 24) + 1;
                event.reply("🚫 No puedes postularte. Te quedan " + diasRestantes + " días de baneo por edad insuficiente.").setEphemeral(true).queue();
                return;
            }

            // Si la edad es menor a 14, banea por 1 año
            if (edad < 14) {
                long unAnoMs = 365L * 24 * 60 * 60 * 1000;
                baneados.put(event.getUser().getId(), ahora + unAnoMs);
                guardarBaneos();
                event.reply("🚫 Lo siento, debes tener al menos 14 años para postularte. Has sido vetado de las postulaciones por 1 año.").setEphemeral(true).queue();
                return;
            }

            event.replyEmbeds(
                    new net.dv8tion.jda.api.EmbedBuilder()
                            .setTitle("¡Formulario recibido!")
                            .setDescription("Gracias, **" + nombre + "**, por tu interés en postularte como **" + capitalize(catLower) + "**.\n\n" +
                                    "Revisa tus mensajes privados, allí comenzaremos con la entrevista.\n\n" +
                                    "> **Recuerda:** No se aceptan respuestas cortas o poco argumentadas.")
                            .setColor(new Color(46, 204, 113))
                            .build()
            ).setEphemeral(true).queue();

            // Iniciar entrevista por DM
            User user = event.getUser();
            user.openPrivateChannel().queue(channel -> {
                channel.sendMessageEmbeds(
                        new net.dv8tion.jda.api.EmbedBuilder()
                                .setTitle("¡Comenzamos tu entrevista!")
                                .setDescription("Hola **" + nombre + "**, gracias por tu interés en el equipo **" + capitalize(catLower) + "**.\n" +
                                        "A continuación te haré varias preguntas. Por favor, responde cada una con suficiente detalle y sinceridad. 😊")
                                .setColor(new Color(41, 128, 185))
                                .build()
                ).queue();
                List<String> preguntas = PLANTILLAS.get(capitalize(catLower));
                EntrevistaContexto ctx = new EntrevistaContexto(preguntas, capitalize(catLower));
                entrevistas.put(user.getId(), ctx);
                channel.sendMessageEmbeds(
                        new net.dv8tion.jda.api.EmbedBuilder()
                                .setDescription("**Pregunta 1 de " + preguntas.size() + ":**\n" + preguntas.get(0))
                                .setColor(new Color(46, 204, 113))
                                .build()
                ).queue();
            });
        }
    }

    private static String capitalize(String s) {
        if (s == null || s.isEmpty()) return s;
        return s.substring(0, 1).toUpperCase() + s.substring(1).toLowerCase();
    }

    // ---- Persistencia de baneos ----
    private static Map<String, Long> cargarBaneos() {
        try {
            File f = new File(BANEOS_FILE);
            if (!f.exists()) return new HashMap<>();
            return mapper.readValue(f, new TypeReference<>(){});
        } catch (Exception e) { e.printStackTrace(); return new HashMap<>(); }
    }
    private static void guardarBaneos() {
        try { mapper.writeValue(new File(BANEOS_FILE), baneados); }
        catch (Exception e) { e.printStackTrace(); }
    }
    // ---- Persistencia canal ----
    private static long cargarCanal() {
        try {
            File f = new File(CANAL_FILE);
            if (!f.exists()) return 0;
            Map<String,Long> m = mapper.readValue(f, new TypeReference<>(){});
            return m.getOrDefault("canal", 0L);
        } catch (Exception e) { return 0; }
    }
    private static void guardarCanal(long id) {
        try {
            Map<String,Long> m = new HashMap<>();
            m.put("canal", id);
            mapper.writeValue(new File(CANAL_FILE), m);
        } catch (Exception e) { e.printStackTrace(); }
    }

    // ---- Contexto Entrevista ----
    private static class EntrevistaContexto {
        final List<String> preguntas;
        final List<String> respuestas = new ArrayList<>();
        final String categoria;
        int idx = 0;
        EntrevistaContexto(List<String> preguntas, String categoria) {
            this.preguntas = preguntas;
            this.categoria = categoria;
        }
    }
}