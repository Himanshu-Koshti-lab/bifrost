package dev.bifrost;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class BifrostApplication {

	public static void main(String[] args) {
		SpringApplication.run(BifrostApplication.class, args);
	}
}
