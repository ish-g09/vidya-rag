package com.vidya;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class VidyaApplication {
    public static void main(String[] args) {
        SpringApplication.run(VidyaApplication.class, args);
    }
}
