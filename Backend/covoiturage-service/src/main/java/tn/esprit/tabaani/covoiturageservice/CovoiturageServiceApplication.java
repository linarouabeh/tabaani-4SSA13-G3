package tn.esprit.tabaani.covoiturageservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.servers.Server;

@SpringBootApplication
@EnableDiscoveryClient
@EnableFeignClients
@OpenAPIDefinition(
        info = @Info(
                title = "API Covoiturage",
                version = "1.0.0"
        ),
        servers = {
                @Server(
                        url = "/",
                        description = "Acces direct"
                ),
                @Server(
                        url = "/covoiturage",
                        description = "Acces via la Gateway"
                )
        }
)
public class CovoiturageServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(
                CovoiturageServiceApplication.class, args
        );
    }
}