package com.rupeeflow.backend;

import com.rupeeflow.backend.repository.UserRepository;
import com.rupeeflow.backend.service.AdminProvisioner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Profile;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/** Minimal non-web entry point for the explicit one-time admin provisioning operation. */
@Configuration(proxyBeanMethods = false)
@Profile("provision-admin")
@EnableAutoConfiguration
@EntityScan("com.rupeeflow.backend.entity")
@EnableJpaRepositories("com.rupeeflow.backend.repository")
@Import(AdminProvisioningApplication.ProvisioningBeans.class)
public class AdminProvisioningApplication {
    public static void main(String[] args) {
        if (args.length != 1 || !"--create-official-admin".equals(args[0])) {
            throw new IllegalArgumentException("Run only with --create-official-admin.");
        }
        String profiles = System.getenv("SPRING_PROFILES_ACTIVE");
        if (profiles == null || java.util.Arrays.stream(profiles.split(","))
                .map(String::trim).noneMatch("provision-admin"::equals)) {
            throw new IllegalStateException("Set SPRING_PROFILES_ACTIVE to include provision-admin.");
        }
        var application = new SpringApplication(AdminProvisioningApplication.class);
        application.setWebApplicationType(WebApplicationType.NONE);
        application.setLogStartupInfo(false);
        application.run(args);
    }

    @org.springframework.context.annotation.Configuration(proxyBeanMethods = false)
    @Profile("provision-admin")
    static class ProvisioningBeans {
        @Bean
        PasswordEncoder provisioningPasswordEncoder() {
            return new BCryptPasswordEncoder();
        }

        @Bean
        AdminProvisioner adminProvisioner(UserRepository users, PasswordEncoder encoder,
                                          org.springframework.jdbc.core.JdbcTemplate jdbc,
                                          @org.springframework.beans.factory.annotation.Value("${DB_NAME:main}") String expectedDatabase) {
            return new AdminProvisioner(users, encoder, jdbc, expectedDatabase);
        }
    }
}
