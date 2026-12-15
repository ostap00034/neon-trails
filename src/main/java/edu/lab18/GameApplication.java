package edu.lab18;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;

@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class GameApplication {
    public static void main(String[] args) {
        if (args.length > 0 && "--client".equals(args[0])) {
            GameClient.main(java.util.Arrays.copyOfRange(args, 1, args.length));
            return;
        }
        if (args.length > 0 && "--play".equals(args[0])) {
            var app = new SpringApplication(GameApplication.class);
            app.setHeadless(false);
            try (var server = app.run()) {
                GameClient.main(new String[]{"127.0.0.1"});
            }
            return;
        }
        SpringApplication.run(GameApplication.class, args);
    }
}
