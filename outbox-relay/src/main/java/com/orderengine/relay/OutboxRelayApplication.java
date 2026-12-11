package com.orderengine.relay;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class OutboxRelayApplication {
    public static void main(String[] args) {
        SpringApplication.run(OutboxRelayApplication.class, args);
    }
}