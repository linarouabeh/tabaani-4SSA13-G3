package tn.esprit.tabaani.location.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, KeycloakJwtConverter converter) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(a -> a
                .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs", "/v3/api-docs/**").permitAll()
                .requestMatchers("/actuator/**").hasRole("ADMIN")
                // Catalogue en lecture : le service Lieux l'appelle sans jeton (Feign)
                .requestMatchers(HttpMethod.GET, "/api/vehicules", "/api/vehicules/*", "/api/vehicules/*/devis").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/vehicules/*/disponibilites").authenticated()
                .requestMatchers("/api/vehicules/**").hasAnyRole("PROPRIETAIRE", "ADMIN")
                .requestMatchers("/api/locations/*/confirmation", "/api/locations/*/inspections",
                        "/api/locations/*/prise-en-charge").hasAnyRole("AGENT", "ADMIN")
                .requestMatchers(HttpMethod.GET, "/api/locations/*").hasAnyRole("USER", "AGENT", "ADMIN", "SERVICE")
                .requestMatchers("/api/locations", "/api/locations/**").hasAnyRole("USER", "AGENT", "ADMIN")
                .anyRequest().authenticated())
            .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(converter)));
        return http.build();
    }
}
