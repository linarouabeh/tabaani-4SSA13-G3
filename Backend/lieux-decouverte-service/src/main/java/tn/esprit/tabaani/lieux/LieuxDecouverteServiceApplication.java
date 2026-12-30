package tn.esprit.tabaani.lieux;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.servers.Server;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

@SpringBootApplication
@EnableFeignClients
@OpenAPIDefinition(
		info = @Info(
				title = "API Lieux et Decouverte",
				version = "1.0.0",
				description = "API REST du microservice Lieux et Decouverte du projet Tabaani"
		),
		servers = {
				@Server(
						url = "/lieux",
						description = "Acces via la Gateway"
				)
		},
		security = {
				@SecurityRequirement(name = "bearerAuth")
		}
)
@SecurityScheme(
		name = "bearerAuth",
		type = SecuritySchemeType.HTTP,
		scheme = "bearer",
		bearerFormat = "JWT",
		description = "Jeton JWT obtenu depuis Keycloak"
)
public class LieuxDecouverteServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(
				LieuxDecouverteServiceApplication.class, args
		);
	}
}