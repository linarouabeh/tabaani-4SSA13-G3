package tn.esprit.tabaani.lieux.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class KeycloakJwtConverterTest {

    private final KeycloakJwtConverter converter =
            new KeycloakJwtConverter();

    private Jwt createJwt(Map<String, Object> claims) {

        return Jwt.withTokenValue("test-token")
                .header("alg", "RS256")
                .subject("test-user-id")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .claims(existingClaims ->
                        existingClaims.putAll(claims))
                .build();
    }

    @Test
    void convertitRoleAdmin() {

        Jwt jwt = createJwt(Map.of(
                "preferred_username", "ibtissem",
                "resource_access", Map.of(
                        "lieux-decouverte-service", Map.of(
                                "roles", List.of("admin")
                        )
                )
        ));

        AbstractAuthenticationToken authentication =
                converter.convert(jwt);

        assertThat(authentication.getName())
                .isEqualTo("ibtissem");

        assertThat(authentication.getAuthorities())
                .extracting(GrantedAuthority::getAuthority)
                .contains("ROLE_ADMIN");
    }

    @Test
    void convertitRoleUser() {

        Jwt jwt = createJwt(Map.of(
                "preferred_username", "ahmed",
                "resource_access", Map.of(
                        "lieux-decouverte-service", Map.of(
                                "roles", List.of("user")
                        )
                )
        ));

        AbstractAuthenticationToken authentication =
                converter.convert(jwt);

        assertThat(authentication.getName())
                .isEqualTo("ahmed");

        assertThat(authentication.getAuthorities())
                .extracting(GrantedAuthority::getAuthority)
                .contains("ROLE_USER")
                .doesNotContain("ROLE_ADMIN");
    }

    @Test
    void ignoreRolesAutresMicroservices() {

        Jwt jwt = createJwt(Map.of(
                "resource_access", Map.of(
                        "covoiturage-service", Map.of(
                                "roles", List.of("admin")
                        ),
                        "lieux-decouverte-service", Map.of(
                                "roles", List.of("user")
                        )
                )
        ));

        assertThat(converter.convert(jwt).getAuthorities())
                .extracting(GrantedAuthority::getAuthority)
                .contains("ROLE_USER")
                .doesNotContain("ROLE_ADMIN");
    }

    @Test
    void accepteTokenSansResourceAccess() {

        Jwt jwt = createJwt(Map.of(
                "preferred_username", "test"
        ));

        assertThat(converter.convert(jwt).getAuthorities())
                .isEmpty();
    }

    @Test
    void conserveScopesOAuth2() {

        Jwt jwt = createJwt(Map.of(
                "scope", "openid profile email",
                "resource_access", Map.of(
                        "lieux-decouverte-service", Map.of(
                                "roles", List.of("user")
                        )
                )
        ));

        assertThat(converter.convert(jwt).getAuthorities())
                .extracting(GrantedAuthority::getAuthority)
                .contains(
                        "SCOPE_openid",
                        "SCOPE_profile",
                        "SCOPE_email",
                        "ROLE_USER"
                );
    }

    @Test
    void utiliseSubjectSiUsernameAbsent() {

        Jwt jwt = createJwt(Map.of());

        assertThat(converter.convert(jwt).getName())
                .isEqualTo("test-user-id");
    }

    @Test
    void ignoreRolesDuRealm() {

        Jwt jwt = createJwt(Map.of(
                "realm_access", Map.of(
                        "roles", List.of("admin")
                )
        ));

        assertThat(converter.convert(jwt).getAuthorities())
                .extracting(GrantedAuthority::getAuthority)
                .doesNotContain("ROLE_ADMIN");
    }

    @Test
    void convertitPlusieursRoles() {

        Jwt jwt = createJwt(Map.of(
                "resource_access", Map.of(
                        "lieux-decouverte-service", Map.of(
                                "roles", List.of("admin", "user")
                        )
                )
        ));

        assertThat(converter.convert(jwt).getAuthorities())
                .extracting(GrantedAuthority::getAuthority)
                .contains("ROLE_ADMIN", "ROLE_USER");
    }
}