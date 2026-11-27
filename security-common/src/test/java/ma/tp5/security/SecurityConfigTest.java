package ma.tp5.security;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties={"spring.security.oauth2.resourceserver.jwt.issuer-uri=http://localhost:8080/realms/bdcc", "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:8080/realms/bdcc/protocol/openid-connect/certs"})
@AutoConfigureMockMvc
class SecurityConfigTest {
    @SpringBootConfiguration @EnableAutoConfiguration @Import({SecurityConfig.class, Endpoint.class})
    static class App {}
    @RestController static class Endpoint {
        @GetMapping({"/api/products", "/api/products/admin"}) String ok() { return "ok"; }
    }
    @Autowired MockMvc mvc;
    @Test void anonymousIsRejected() throws Exception {
        mvc.perform(get("/api/products")).andExpect(status().isUnauthorized());
    }
    @Test void userReadsButCannotAdminister() throws Exception {
        var user = jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"));
        mvc.perform(get("/api/products").with(user)).andExpect(status().isOk());
        mvc.perform(get("/api/products/admin").with(user)).andExpect(status().isForbidden());
    }
    @Test void adminCanAdministerAndMissingRoleIsForbidden() throws Exception {
        mvc.perform(get("/api/products/admin").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
            .andExpect(status().isOk());
        mvc.perform(get("/api/products").with(jwt().authorities(List.of()))).andExpect(status().isForbidden());
    }
    @Test void converterReadsRealmRolesAndHandlesMissingOrMalformedClaims() {
        for (Map<String,Object> claims : List.of(Map.<String,Object>of("realm_access", Map.of("roles", List.of("USER", "ADMIN", 42))), Map.<String,Object>of("realm_access", "bad"), Map.<String,Object>of())) {
            var tokenClaims = new java.util.HashMap<String, Object>(claims);
            tokenClaims.put("sub", "user1");
            var token = new Jwt("test", Instant.now(), Instant.now().plusSeconds(60),
                Map.of("alg", "RS256"), tokenClaims);
            assertThat(SecurityConfig.roles(token).stream().map(a -> a.getAuthority()).toList())
                .isEqualTo(claims.get("realm_access") instanceof Map ? List.of("ROLE_USER", "ROLE_ADMIN") : List.of());
        }
    }
}
