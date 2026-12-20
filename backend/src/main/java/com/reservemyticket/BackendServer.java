package com.reservemyticket;

import com.reservemyticket.config.DatabaseConfig;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class BackendServer {
    public static void main(String[] args) {
        SpringApplication.run(BackendServer.class, args);
    }

    @Bean
    CommandLineRunner initializeDatabase() {
        return args -> DatabaseConfig.initialize();
    }
}
