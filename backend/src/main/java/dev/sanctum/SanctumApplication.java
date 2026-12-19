package dev.sanctum;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class SanctumApplication {

	public static void main(String[] args) {
		SpringApplication.run(SanctumApplication.class, args);
	}
}
