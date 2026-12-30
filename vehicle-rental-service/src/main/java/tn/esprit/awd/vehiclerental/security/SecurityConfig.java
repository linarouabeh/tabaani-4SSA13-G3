package tn.esprit.awd.vehiclerental.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Resource Server OAuth2 : valide les JWT émis par Keycloak (realm "tabaani").
 * tabaani.security.enabled=false (défaut) -> tout est ouvert (validation 1, tests locaux).
 * Rôles lus dans le claim realm_access.roles : CLIENT, PROPRIETAIRE, AGENT, ADMIN.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Value("${tabaani.security.enabled:false}")
    private boolean enabled;

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http.csrf(c -> c.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        if (!enabled) {
            return http.authorizeHttpRequests(a -> a.anyRequest().permitAll()).build();
        }
        return http
            .authorizeHttpRequests(a -> a
                .requestMatchers("/actuator/health", "/actuator/info", "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html",
                                 "/", "/index.html").permitAll()
                .requestMatchers("/actuator/**").hasRole("ADMIN")
                // Catalogue : lecture pour tout utilisateur connecté, écriture pour le propriétaire / admin
                .requestMatchers(HttpMethod.GET, "/api/vehicules/**").authenticated()
                .requestMatchers("/api/vehicules/**").hasAnyRole("PROPRIETAIRE", "ADMIN")
                // Locations : caution et états des lieux = agent / admin ; réservation = client connecté
                .requestMatchers(HttpMethod.PATCH, "/api/locations/*/confirmation").hasAnyRole("AGENT", "ADMIN")
                .requestMatchers("/api/locations/*/inspections").hasAnyRole("AGENT", "ADMIN")
                .requestMatchers("/api/locations/*/prise-en-charge").hasAnyRole("AGENT", "ADMIN")
                .requestMatchers(HttpMethod.GET, "/api/locations/*/dossier").hasAnyRole("AGENT", "ADMIN", "CLIENT")
                .requestMatchers(HttpMethod.GET, "/api/locations/*").hasAnyRole("CLIENT", "AGENT", "ADMIN", "SERVICE")
                .requestMatchers("/api/locations/**").hasAnyRole("CLIENT", "AGENT", "ADMIN")
                .anyRequest().authenticated())
            .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(jwtConverter())))
            .build();
    }

    private JwtAuthenticationConverter jwtConverter() {
        JwtAuthenticationConverter c = new JwtAuthenticationConverter();
        Converter<Jwt, Collection<GrantedAuthority>> roles = SecurityConfig::realmRoles;
        c.setJwtGrantedAuthoritiesConverter(roles);
        return c;
    }

    static Collection<GrantedAuthority> realmRoles(Jwt jwt) {
        Object realm = jwt.getClaim("realm_access");
        if (realm instanceof Map<?, ?> m && m.get("roles") instanceof Collection<?> roles) {
            return roles.stream().map(r -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + r)).toList();
        }
        return List.of();
    }
}
