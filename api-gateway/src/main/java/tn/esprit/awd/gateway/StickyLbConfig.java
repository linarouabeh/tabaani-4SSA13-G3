package tn.esprit.awd.gateway;

import org.springframework.cloud.loadbalancer.core.ServiceInstanceListSupplier;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;

/**
 * Algorithme "session collante" (request-based sticky session), appliqué uniquement à USER-SERVICE :
 * un client qui renvoie le cookie sc-lb-instance-id reste sur la même instance.
 * Sans cookie, le choix se fait en round robin. Volontairement SANS @Configuration.
 */
public class StickyLbConfig {

    @Bean
    ServiceInstanceListSupplier discoveryClientServiceInstanceListSupplier(ConfigurableApplicationContext context) {
        return ServiceInstanceListSupplier.builder()
                .withDiscoveryClient()
                .withRequestBasedStickySession()
                .build(context);
    }
}
