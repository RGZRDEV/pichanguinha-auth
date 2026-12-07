package com.rigozdev.pichanguinha_auth;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class PichanguinhaAuthApplication {

	public static void main(String[] args) {
		SpringApplication.run(PichanguinhaAuthApplication.class, args);
	}
}
