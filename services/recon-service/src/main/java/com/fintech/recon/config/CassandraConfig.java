package com.fintech.recon.config;

import com.datastax.oss.driver.api.core.CqlSession;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.net.InetSocketAddress;

@Configuration
public class CassandraConfig {

    @Value("${cassandra.contactPoints}")
    private String contactPoints;

    @Value("${cassandra.keyspace}")
    private String keyspace;

    @Value("${cassandra.localDatacenter}")
    private String localDatacenter;

    @Bean
    public CqlSession cqlSession() {
        String[] hosts = contactPoints.split(",");
        String host = hosts[0].split(":")[0];
        int port = hosts[0].contains(":") ? 
                Integer.parseInt(hosts[0].split(":")[1]) : 9042;

        return CqlSession.builder()
                .addContactPoint(new InetSocketAddress(host, port))
                .withLocalDatacenter(localDatacenter)
                .withKeyspace(keyspace)
                .build();
    }
}
