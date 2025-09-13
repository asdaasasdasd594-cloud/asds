import net.dv8tion.jda.api.JDABuilder;
import net.dv8tion.jda.api.entities.Activity;
import javax.security.auth.login.LoginException;

public class Main {
    public static void main(String[] args) throws LoginException {
        JDABuilder.createDefault("TU_TOKEN")
            .addEventListeners(new PostulacionesListener())
            .setActivity(Activity.playing("Postulaciones"))
            .build();
    }
}