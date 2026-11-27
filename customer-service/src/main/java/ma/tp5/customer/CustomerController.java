package ma.tp5.customer;
import java.util.List;
import java.util.Map;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
@RestController
@RequestMapping("/api/customers")
public class CustomerController {
    public record Customer(long id, String name, String email) {}
    @GetMapping
    public List<Customer> all() { return List.of(new Customer(1, "Client Démo", "client@example.com"), new Customer(2, "Client Test", "test@example.com")); }
    @GetMapping("/admin")
    public Map<String, String> admin(Authentication auth) {
        return Map.of("service", "customer-service", "message", "Accès administrateur autorisé", "user", auth.getName());
    }
}
