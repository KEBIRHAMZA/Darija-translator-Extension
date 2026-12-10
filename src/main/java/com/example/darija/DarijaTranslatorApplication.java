package com.example.darija;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class DarijaTranslatorApplication {

    public static void main(String[] args) {
        SpringApplication.run(DarijaTranslatorApplication.class, args);
    }
}
