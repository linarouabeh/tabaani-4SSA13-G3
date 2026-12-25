
package tn.esprit.tabaani.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
		"eureka.client.enabled=false",
		"spring.cloud.discovery.enabled=false",
		"spring.cloud.service-registry.auto-registration.enabled=false",
		"management.health.discovery.enabled=false",
		"server.port=0"
})
class GatewayServiceApplicationTests {

	@Test
	void contextLoads() {
	}
}
