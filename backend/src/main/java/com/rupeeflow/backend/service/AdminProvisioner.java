package com.rupeeflow.backend.service;

import com.rupeeflow.backend.entity.User;
import com.rupeeflow.backend.enums.AccountStatus;
import com.rupeeflow.backend.enums.Role;
import com.rupeeflow.backend.repository.UserRepository;
import java.io.Console;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/** One-shot CLI provisioner enabled only by explicitly activating the provision-admin profile. */
@Component
@Profile("provision-admin")
public class AdminProvisioner implements CommandLineRunner {
    private static final String ADMIN_EMAIL = "rupeeflow.auth.india@gmail.com";
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JdbcTemplate jdbc;
    private final String expectedDatabase;

    public AdminProvisioner(UserRepository users, PasswordEncoder encoder, JdbcTemplate jdbc,
                            @Value("${DB_NAME:main}") String expectedDatabase) {
        this.users = users;
        this.encoder = encoder;
        this.jdbc = jdbc;
        this.expectedDatabase = expectedDatabase;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (args.length != 1 || !"--create-official-admin".equals(args[0])) {
            throw new IllegalArgumentException("Provisioning requires --create-official-admin.");
        }
        String normalized = ADMIN_EMAIL.trim().toLowerCase(Locale.ROOT);
        var identity = jdbc.queryForMap("SELECT DATABASE() AS db_name, @@hostname AS db_host");
        String database = String.valueOf(identity.get("db_name"));
        String host = String.valueOf(identity.get("db_host"));
        if (!expectedDatabase.equals(database)) throw new IllegalStateException("Connected database does not match DB_NAME; no account was changed.");
        Console console = System.console();
        if (console == null) throw new IllegalStateException("Use a real interactive terminal to confirm the database and enter the password privately.");
        String confirmation = "CREATE-ADMIN:" + host + "/" + database;
        System.out.println("Connected database identity: " + host + "/" + database);
        if (!confirmation.equals(console.readLine("Type " + confirmation + " to confirm this database: "))) {
            throw new IllegalStateException("Database confirmation did not match; no account was changed.");
        }
        if (users.findByEmailNormalizedAndRole(normalized, Role.ADMIN).isPresent()) {
            throw new IllegalStateException("The official ADMIN already exists; no account was changed.");
        }
        if (users.findByEmailNormalizedAndRole(normalized, Role.USER).isPresent()) {
            throw new IllegalStateException("An account with the official email already exists as USER; no account was changed.");
        }
        char[] first = console.readPassword("New official ADMIN password (hidden): ");
        char[] second = console.readPassword("Confirm password (hidden): ");
        try {
            if (!Arrays.equals(first, second)) throw new IllegalArgumentException("Passwords did not match; no account was created.");
            String password = new String(first);
            int bytes = password.getBytes(StandardCharsets.UTF_8).length;
            if (bytes < 8 || bytes > 72) throw new IllegalArgumentException("Password must be 8 to 72 UTF-8 bytes.");
            User user = new User();
            user.setFullName("RupeeFlow Administrator");
            user.setEmail(normalized);
            user.setEmailNormalized(normalized);
            user.setPasswordHash(encoder.encode(password));
            user.setRole(Role.ADMIN);
            user.setStatus(AccountStatus.ACTIVE);
            users.saveAndFlush(user);
            System.out.println("Provisioned official ADMIN: " + normalized + " (ACTIVE).");
        } finally {
            Arrays.fill(first, '\0');
            Arrays.fill(second, '\0');
        }
    }
}
