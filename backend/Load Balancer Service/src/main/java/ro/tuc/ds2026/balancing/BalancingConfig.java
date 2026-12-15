package ro.tuc.ds2026.balancing;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class BalancingConfig {

    @Bean
    public ReplicaSelector replicaSelector(@Value("${lb.replicas:1}") int replicas,
                                           @Value("${lb.virtual-nodes:160}") int virtualNodes,
                                           @Value("${lb.weights:}") String weights) {
        return new ConsistentHashRing(replicas, virtualNodes, ConsistentHashRing.parseWeights(weights, replicas));
    }
}
