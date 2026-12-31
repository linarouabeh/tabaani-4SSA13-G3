package tn.esprit.marketplace.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import java.util.*;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {
    // Client Keycloak dont on lit les roles admin / user (realm de l'equipe)
    @Value("${app.security.roles-client:lieux-decouverte-service}")
    private String rolesClient;

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http.csrf(c -> c.disable())
            .authorizeHttpRequests(a -> a
                .requestMatchers("/actuator/health", "/actuator/info", "/v3/api-docs/**",
                                 "/swagger-ui/**", "/swagger-ui.html", "/error").permitAll()
                // appeles par les microservices Voyages et Lieux
                .requestMatchers(HttpMethod.GET, "/api/materiels", "/api/gears/availability").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/**").hasAnyRole("user", "admin")
                .requestMatchers("/api/categories/**").hasRole("admin")
                .requestMatchers(HttpMethod.DELETE, "/api/gears/**").hasRole("admin")
                .anyRequest().hasAnyRole("user", "admin"))
            .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(converter())));
        return http.build();
    }

    // Roles comme dans le cours : resource_access -> apiGateway -> roles
    private JwtAuthenticationConverter converter() {
        JwtAuthenticationConverter conv = new JwtAuthenticationConverter();
        conv.setJwtGrantedAuthoritiesConverter(jwt -> {
            Map<String, Object> access = jwt.getClaim("resource_access");
            List<GrantedAuthority> out = new ArrayList<>();
            if (access != null && access.get(rolesClient) instanceof Map<?, ?> client
                    && client.get("roles") instanceof Collection<?> roles) {
                roles.forEach(r -> out.add(new SimpleGrantedAuthority("ROLE_" + r)));
            }
            return out;
        });
        return conv;
    }
}
