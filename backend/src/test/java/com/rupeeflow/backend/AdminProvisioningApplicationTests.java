package com.rupeeflow.backend;

import com.rupeeflow.backend.repository.UserRepository;
import com.rupeeflow.backend.service.AdminProvisioner;
import com.rupeeflow.backend.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

import static org.assertj.core.api.Assertions.assertThat;

class AdminProvisioningApplicationTests {
    private ApplicationContextRunner runner(String... profiles) {
        return new ApplicationContextRunner()
                .withUserConfiguration(AdminProvisioningApplication.class)
                .withPropertyValues(
                        "spring.profiles.active=" + String.join(",", profiles),
                        "spring.datasource.url=jdbc:h2:mem:provision-context;MODE=MySQL;DB_CLOSE_DELAY=-1",
                        "spring.datasource.driver-class-name=org.h2.Driver",
                        "spring.datasource.username=sa",
                        "spring.datasource.password=",
                        "spring.jpa.hibernate.ddl-auto=create-drop",
                        "DB_NAME=main");
    }

    @Test void explicitProvisionProfileLoadsOnlyProvisioningInfrastructure() {
        runner("prod", "provision-admin").run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(UserRepository.class);
            assertThat(context).hasSingleBean(PasswordEncoder.class);
            assertThat(context).hasSingleBean(AdminProvisioner.class);
            assertThat(context).doesNotHaveBean(AuthService.class);
            assertThat(context).doesNotHaveBean(AuthenticationConfiguration.class);
            assertThat(context).doesNotHaveBean(SecurityFilterChain.class);
        });
    }

    @Test void normalBackendEntryPointStillUsesItsExistingConfiguration() {
        assertThat(BackendApplication.class.getAnnotation(org.springframework.boot.autoconfigure.SpringBootApplication.class)).isNotNull();
    }

    @Test void provisionerIsAbsentWithoutExplicitProvisionProfile() {
        runner("prod").run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).doesNotHaveBean(UserRepository.class);
            assertThat(context).doesNotHaveBean(PasswordEncoder.class);
            assertThat(context).doesNotHaveBean(AdminProvisioner.class);
            assertThat(context).doesNotHaveBean(AuthenticationConfiguration.class);
            assertThat(context).doesNotHaveBean(SecurityFilterChain.class);
        });
    }
}
