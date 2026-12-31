package tn.esprit.marketplace.config;

import io.swagger.v3.oas.models.*;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.*;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import java.util.List;

@Configuration
public class OpenApiConfig {
    @Bean
    OpenAPI api(@Value("${app.public-url:/}") String url) {
        return new OpenAPI()
            .info(new Info().title("Marketplace de materiel").version("1.0")
                  .description("Annonces, reservations, cautions, avis et recommandations"))
            .servers(List.of(new Server().url(url)))
            .components(new Components().addSecuritySchemes("bearer",
                  new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
            .addSecurityItem(new SecurityRequirement().addList("bearer"));
    }
}
