package aquarium;

import aquarium.account.AccountService;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class Aquarium {
    public static void main(String[] args) {
        var app = new SpringApplication(Aquarium.class);
        if (args.length == 0) {
            app.run();
            return;
        }
        if (args.length < 2 || args.length > 3 || !args[0].equals("create-account")
                || (args.length == 3 && !args[2].equals("--demo"))) {
            throw new IllegalArgumentException("create-account <имя> [--demo]");
        }
        app.setWebApplicationType(WebApplicationType.NONE);
        try (var context = app.run()) {
            String password = context.getBean(AccountService.class).create(args[1], args.length == 3);
            System.out.println("Пароль: " + password);
        }
    }
}
