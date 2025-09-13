import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.User;

public class PostulacionUtils {
    public static net.dv8tion.jda.api.entities.MessageEmbed buildResumenEmbed(User user) {
        return new EmbedBuilder()
                .setTitle("¡Gracias por tu interés en postularte!")
                .setDescription("Pulsa **Aceptar** si quieres continuar con la postulación oficial y responder una entrevista.\n"
                        + "O pulsa **Rechazar** si prefieres no seguir con el proceso.")
                .setColor(java.awt.Color.BLUE)
                .setFooter("J.A.R.V.I.S X | Sistema de postulaciones", user.getAvatarUrl())
                .build();
    }
}