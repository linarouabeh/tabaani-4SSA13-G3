package tn.esprit.tabaani.gateway.config;

import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClient;
import org.springframework.cloud.loadbalancer.core.RandomLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ReactorLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ServiceInstanceListSupplier;
import org.springframework.cloud.loadbalancer.support.LoadBalancerClientFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;

@Configuration
@Profile("random-lieux")
@LoadBalancerClient(
        name = "lieux-decouverte-service",
        configuration = RandomLoadBalancerConfig.AlgorithmConfig.class
)
public class RandomLoadBalancerConfig {

    public static class AlgorithmConfig {

        @Bean
        ReactorLoadBalancer<ServiceInstance> randomLoadBalancer(
                Environment environment,
                LoadBalancerClientFactory factory) {

            String name = environment.getProperty(
                    LoadBalancerClientFactory.PROPERTY_NAME
            );

            return new RandomLoadBalancer(
                    factory.getLazyProvider(
                            name, ServiceInstanceListSupplier.class
                    ),
                    name
            );
        }
    }
}