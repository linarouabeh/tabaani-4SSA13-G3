package tn.esprit.tabaani.lieux;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.servers.Server;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableFeignClients
@OpenAPIDefinition(
		info = @Info(
				title = "API Lieux et Decouverte",
				version = "1.0.0"
		),
		servers = {
				@Server(
						url = "/lieux",
						description = "Acces via la Gateway"
				)
		}
)
public class LieuxDecouverteServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(
				LieuxDecouverteServiceApplication.class, args
		);
	}
}