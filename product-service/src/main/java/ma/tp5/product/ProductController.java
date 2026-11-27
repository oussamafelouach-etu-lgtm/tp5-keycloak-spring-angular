package ma.tp5.product;
import java.util.List;
import java.util.Map;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
@RestController
@RequestMapping("/api/products")
public class ProductController {
    public record Product(long id, String name, double price) {}
    @GetMapping
    public List<Product> all() { return List.of(new Product(1, "Ordinateur", 8500), new Product(2, "Clavier", 250)); }
    @GetMapping("/admin")
    public Map<String, String> admin(Authentication auth) {
        return Map.of("service", "product-service", "message", "Accès administrateur autorisé", "user", auth.getName());
    }
}
