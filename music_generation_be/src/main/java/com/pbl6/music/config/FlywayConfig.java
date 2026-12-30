package com.pbl6.music.config;

import lombok.extern.slf4j.Slf4j;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.ErrorCode;
import org.flywaydb.core.api.output.ValidateOutput;
import org.flywaydb.core.api.output.ValidateResult;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Set;

@Configuration
@Slf4j
public class FlywayConfig {

    /** These files were edited after some databases had run them, so their checksums may differ. */
    private static final Set<String> EDITED_VERSIONS = Set.of("0", "1");

    private final String locations;
    private final String url;
    private final String username;
    private final String password;

    public FlywayConfig(@Value("${spring.flyway.locations}") String locations,
                        @Value("${spring.datasource.url}") String url,
                        @Value("${spring.datasource.username}") String username,
                        @Value("${spring.datasource.password}") String password) {
        this.locations = locations;
        this.url = url;
        this.username = username;
        this.password = password;
    }

    @Bean
    public Flyway flyway() {
        createDatabaseIfNotExists();
        Flyway flyway = Flyway.configure()
                .dataSource(url, username, password)
                .locations(locations)
                .baselineOnMigrate(true)
                .ignoreMigrationPatterns("*:pending")
                .load();
        if (onlyEditedVersionsDiffer(flyway.validateWithResult())) {
            log.warn("Accepting the edited migrations {} of an older database", EDITED_VERSIONS);
            flyway.repair();
        }
        flyway.migrate();
        return flyway;
    }

    /** Any other difference still stops the startup in migrate(). */
    private static boolean onlyEditedVersionsDiffer(ValidateResult result) {
        return !result.invalidMigrations.isEmpty()
                && result.invalidMigrations.stream().allMatch(FlywayConfig::isEditedVersion);
    }

    private static boolean isEditedVersion(ValidateOutput migration) {
        return migration.errorDetails.errorCode == ErrorCode.CHECKSUM_MISMATCH
                && EDITED_VERSIONS.contains(migration.version);
    }

    private void createDatabaseIfNotExists() {
        int nameStart = url.lastIndexOf('/') + 1;
        String databaseName = url.substring(nameStart).split("\\?")[0];
        try (Connection connection = DriverManager.getConnection(url.substring(0, nameStart), username, password);
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("CREATE DATABASE IF NOT EXISTS " + databaseName);
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to create database: " + databaseName, e);
        }
    }
}
