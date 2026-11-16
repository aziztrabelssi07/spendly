
package com.spendly.spendlyapi;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class SpendlyBackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(SpendlyBackendApplication.class, args);
    }
}
