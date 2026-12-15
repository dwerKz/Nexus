package ro.tuc.ds2026.messaging;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class BrokerConfig {

    @Bean("syncBroker")
    public BrokerSettings syncBroker(@Value("${sync.broker.host:localhost}") String host,
                                     @Value("${sync.broker.port:5673}") int port,
                                     @Value("${sync.broker.username:guest}") String username,
                                     @Value("${sync.broker.password:guest}") String password,
                                     @Value("${sync.broker.virtual-host:/}") String virtualHost) {
        return new BrokerSettings(host, port, username, password, virtualHost);
    }

    @Bean("dataBroker")
    public BrokerSettings dataBroker(@Value("${data.broker.host:localhost}") String host,
                                     @Value("${data.broker.port:5672}") int port,
                                     @Value("${data.broker.username:guest}") String username,
                                     @Value("${data.broker.password:guest}") String password,
                                     @Value("${data.broker.virtual-host:/}") String virtualHost) {
        return new BrokerSettings(host, port, username, password, virtualHost);
    }
}
