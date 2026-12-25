package com.relay.backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@SpringBootApplication
public class RelayBackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(RelayBackendApplication.class, args);
    }
}
