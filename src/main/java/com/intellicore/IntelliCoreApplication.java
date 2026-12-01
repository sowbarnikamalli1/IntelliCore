package com.intellicore;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * IntelliCore - Enterprise API Management and Security Platform
 * Main application entry point.
 */
@SpringBootApplication
@EnableScheduling
public class IntelliCoreApplication {

    public static void main(String[] args) {
        SpringApplication.run(IntelliCoreApplication.class, args);
    }
}
