package tn.esprit.awd.gateway;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.loadbalancer.core.RandomLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ReactorLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ServiceInstanceListSupplier;
import org.springframework.cloud.loadbalancer.support.LoadBalancerClientFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;

/**
 * Algorithme RANDOM, appliqué uniquement à VEHICLE-RENTAL-SERVICE (voir @LoadBalancerClient).
 * Volontairement SANS @Configuration : sinon il serait appliqué à tous les microservices.
 */
public class RandomLbConfig {

    @Bean
    ReactorLoadBalancer<ServiceInstance> randomLoadBalancer(Environment env, LoadBalancerClientFactory factory) {
        String name = env.getProperty(LoadBalancerClientFactory.PROPERTY_NAME);
        ObjectProvider<ServiceInstanceListSupplier> supplier =
                factory.getLazyProvider(name, ServiceInstanceListSupplier.class);
        return new RandomLoadBalancer(supplier, name);
    }
}
