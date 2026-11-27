package ma.tp5.customer;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;
import ma.tp5.security.SecurityConfig;
@SpringBootApplication
@Import(SecurityConfig.class)
public class Application {
    public static void main(String[] args) { SpringApplication.run(Application.class, args); }
}
