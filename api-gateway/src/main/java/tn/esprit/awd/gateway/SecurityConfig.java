package tn.esprit.awd.gateway;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverterAdapter;
import org.springframework.security.web.server.SecurityWebFilterChain;
import reactor.core.publisher.Mono;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Point d'entrée unique : la Gateway authentifie (JWT Keycloak valide ?) puis transmet le jeton aux MS,
 * qui appliquent l'autorisation par rôle. tabaani.security.enabled=false (défaut) -> tout est ouvert.
 */
@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    @Value("${tabaani.security.enabled:false}")
    private boolean enabled;

    @Bean
    SecurityWebFilterChain springSecurityFilterChain(ServerHttpSecurity http) {
        http.csrf(ServerHttpSecurity.CsrfSpec::disable);
        if (!enabled) {
            return http.authorizeExchange(a -> a.anyExchange().permitAll()).build();
        }
        return http
            .authorizeExchange(a -> a
                .pathMatchers("/actuator/**", "/swagger-ui.html", "/swagger-ui/**", "/webjars/**",
                              "/v3/api-docs/**", "/*/v3/api-docs", "/*/v3/api-docs/**").permitAll()
                .anyExchange().authenticated())
            .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(converter())))
            .build();
    }

    private Converter<Jwt, Mono<AbstractAuthenticationToken>> converter() {
        JwtAuthenticationConverter c = new JwtAuthenticationConverter();
        Converter<Jwt, Collection<GrantedAuthority>> roles = SecurityConfig::realmRoles;
        c.setJwtGrantedAuthoritiesConverter(roles);
        return new ReactiveJwtAuthenticationConverterAdapter(c);
    }

    static Collection<GrantedAuthority> realmRoles(Jwt jwt) {
        Object realm = jwt.getClaim("realm_access");
        if (realm instanceof Map<?, ?> m && m.get("roles") instanceof Collection<?> roles) {
            return roles.stream().map(r -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + r)).toList();
        }
        return List.of();
    }
}
