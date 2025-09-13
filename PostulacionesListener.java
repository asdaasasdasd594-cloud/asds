import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.*;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.events.interaction.ModalInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.components.ActionRow;
import net.dv8tion.jda.api.interactions.components.buttons.Button;
import net.dv8tion.jda.api.interactions.components.text.TextInput;
import net.dv8tion.jda.api.interactions.components.text.TextInputStyle;
import net.dv8tion.jda.api.interactions.modals.Modal;

import javax.annotation.Nonnull;
import java.util.*;
import java.util.concurrent.TimeUnit;

public class PostulacionesListener extends ListenerAdapter {

    // Canal donde se enviarán las postulaciones completadas
    private static TextChannel canalPostulaciones = null;

    // Plantillas y lógica previa igual que antes...
    private static final Map<String, List<String>> PLANTILLAS = new HashMap<>();
    private static final Set<String> RESPUESTAS_INVALIDAS = Set.of(
            "si", "sí", "no", "nope", "nop", "si.", "no.", "noo", "yep", "yes"
    );
    private final Map<String, EntrevistaContexto> entrevistas = new HashMap<>();

    static {
        // ... PLANTILLAS igual que ejemplo anterior ...
    }

    @Override
    public void onMessageReceived(@Nonnull MessageReceivedEvent event) {
        if (event.isFromGuild() && !event.getAuthor().isBot()) {
            // Comando para postularse
            if (event.getMessage().getContentRaw().equalsIgnoreCase("!p")) {
                Button postularBtn = Button.primary("postular_btn", "📝 Postularme");
                event.getChannel().sendMessageEmbeds(
                        new EmbedBuilder()
                                .setTitle("¡Bienvenido al sistema de postulaciones!")
                                .setDescription("¿Te gustaría formar parte del equipo? Pulsa el botón para comenzar tu postulación.\n\n" +
                                        "> **IMPORTANTE:** Lee bien cada pregunta y responde con detalles. No se aceptan respuestas como 'sí' o 'no'.")
                                .setColor(0x3498db)
                                .build())
                        .setActionRow(postularBtn).queue();
            }
            // Comando para seleccionar canal de postulaciones
            if (event.getMessage().getContentRaw().startsWith("!pch")) {
                if (!event.getMember().hasPermission(Permission.MANAGE_CHANNEL)) {
                    event.getChannel().sendMessage("🚫 No tienes permisos para usar este comando.").queue();
                    return;
                }
                canalPostulaciones = event.getTextChannel();
                event.getChannel().sendMessage("✅ Este canal ha sido establecido para recibir las postulaciones completadas.").queue();
            }
        }

        // Entrevista: manejar respuestas de DM
        if (!event.isFromGuild() && entrevistas.containsKey(event.getAuthor().getId())) {
            EntrevistaContexto ctx = entrevistas.get(event.getAuthor().getId());
            String respuesta = event.getMessage().getContentRaw().trim();
            String respuestaMin = respuesta.toLowerCase();
            // Si respuesta inválida
            if (RESPUESTAS_INVALIDAS.contains(respuestaMin) || respuesta.split("\\s+").length < 4) {
                event.getMessage().delete().queue();
                event.getChannel().sendMessageEmbeds(
                        new EmbedBuilder()
                                .setTitle("¡Responde con más detalle!")
                                .setDescription(event.getAuthor().getName() + ", por favor añade más argumentos a tu respuesta.\n\n" +
                                        "No se aceptan respuestas como 'sí', 'no' o similares. Intenta explicar tu postura o experiencia.")
                                .setColor(0xe74c3c)
                                .build()
                ).queue(msg -> msg.delete().queueAfter(8, TimeUnit.SECONDS));
                event.getChannel().sendMessage("Por favor responde de forma más detallada:\n" + ctx.preguntas.get(ctx.idx)).queue();
                return;
            }
            ctx.respuestas.add(respuesta);
            ctx.idx++;
            if (ctx.idx < ctx.preguntas.size()) {
                event.getChannel().sendMessageEmbeds(
                        new EmbedBuilder()
                                .setDescription("**Pregunta " + (ctx.idx + 1) + " de " + ctx.preguntas.size() + ":**\n" + ctx.preguntas.get(ctx.idx))
                                .setColor(0x2ecc71)
                                .build()).queue();
            } else {
                // Entrevista terminada, mostrar resumen al usuario
                StringBuilder resumen = new StringBuilder();
                resumen.append("¡🎉 Gracias por completar la entrevista! Tu postulación será revisada por el staff.\n\n");
                for (int i = 0; i < ctx.preguntas.size(); i++) {
                    resumen.append("**").append(ctx.preguntas.get(i)).append("**\n")
                            .append(ctx.respuestas.get(i)).append("\n\n");
                }
                event.getChannel().sendMessageEmbeds(
                        new EmbedBuilder()
                                .setTitle("Postulación completada")
                                .setDescription(resumen.toString())
                                .setColor(0x3498db)
                                .build()).queue();

                // Enviar las respuestas al canal de postulaciones si está configurado
                if (canalPostulaciones != null) {
                    canalPostulaciones.sendMessageEmbeds(
                            new EmbedBuilder()
                                    .setTitle("📋 Nueva postulación recibida")
                                    .setDescription("**Usuario:** " + event.getAuthor().getAsTag() + " (" + event.getAuthor().getId() + ")\n" +
                                            "**Categoría:** " + ctx.categoria + "\n\n" +
                                            "Respuestas:")
                                    .setColor(0x9b59b6)
                                    .build()
                    ).queue();

                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < ctx.preguntas.size(); i++) {
                        sb.append("**").append(i + 1).append(". ").append(ctx.preguntas.get(i)).append("**\n")
                                .append(ctx.respuestas.get(i)).append("\n\n");
                    }
                    canalPostulaciones.sendMessage(sb.toString()).queue();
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

            // Chequeo de edad mínima y baneo
            if (edad < 14) {
                // aquí deberías añadir tu lógica de baneo persistente
                event.reply("🚫 Lo siento, debes tener al menos 14 años para postularte. Has sido vetado de las postulaciones por 1 año.").setEphemeral(true).queue();
                return;
            }

            event.replyEmbeds(
                    new EmbedBuilder()
                            .setTitle("¡Formulario recibido!")
                            .setDescription("Gracias, **" + nombre + "**, por tu interés en postularte como **" + capitalize(catLower) + "**.\n\n" +
                                    "Revisa tus mensajes privados, allí comenzaremos con la entrevista.\n\n" +
                                    "> **Recuerda:** No se aceptan respuestas cortas o poco argumentadas.")
                            .setColor(0x2ecc71)
                            .build()
            ).setEphemeral(true).queue();

            // Inicia la entrevista por DM
            User user = event.getUser();
            user.openPrivateChannel().queue(channel -> {
                channel.sendMessageEmbeds(
                        new EmbedBuilder()
                                .setTitle("¡Comenzamos tu entrevista!")
                                .setDescription("Hola **" + nombre + "**, gracias por tu interés en el equipo **" + capitalize(catLower) + "**.\n" +
                                        "A continuación te haré varias preguntas. Por favor, responde cada una con suficiente detalle y sinceridad. 😊")
                                .setColor(0x2980b9)
                                .build()
                ).queue();
                List<String> preguntas = PLANTILLAS.get(capitalize(catLower));
                EntrevistaContexto ctx = new EntrevistaContexto(preguntas, capitalize(catLower));
                entrevistas.put(user.getId(), ctx);
                channel.sendMessageEmbeds(
                        new EmbedBuilder()
                                .setDescription("**Pregunta 1 de " + preguntas.size() + ":**\n" + preguntas.get(0))
                                .setColor(0x2ecc71)
                                .build()
                ).queue();
            });
        }
    }

    private static String capitalize(String s) {
        if (s == null || s.isEmpty()) return s;
        return s.substring(0, 1).toUpperCase() + s.substring(1).toLowerCase();
    }

    // Contexto de entrevista por usuario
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