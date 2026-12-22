package com.rupeeflow.backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class BackendApplication {

	public static void main(String[] args) {
		String profiles = System.getenv("SPRING_PROFILES_ACTIVE");
		if (profiles != null && java.util.Arrays.stream(profiles.split(","))
				.map(String::trim).anyMatch("provision-admin"::equals)) {
			AdminProvisioningApplication.main(args);
			return;
		}
		SpringApplication.run(BackendApplication.class, args);
	}

}
