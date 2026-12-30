package com.pbl6.music.config;

import org.flywaydb.core.api.FlywayException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers
class FlywayConfigTests {

    @Container
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.0")
            .withDatabaseName("PBL6").withUsername("root").withPassword("test");

    @BeforeEach
    void migrateEmptyDatabase() throws SQLException {
        execute("DROP DATABASE PBL6");
        execute("CREATE DATABASE PBL6");
        start();
    }

    @Test
    void acceptsAnOldDatabaseThatRanEarlierVersionsOfTheFirstMigrations() throws SQLException {
        execute("UPDATE PBL6.flyway_schema_history SET checksum = 945091011 WHERE version = '0'");
        execute("UPDATE PBL6.flyway_schema_history SET checksum = 2076741603 WHERE version = '1'");
        assertThatCode(FlywayConfigTests::start).doesNotThrowAnyException();
    }

    @Test
    void refusesAnyOtherEditedMigration() throws SQLException {
        execute("UPDATE PBL6.flyway_schema_history SET checksum = 1 WHERE version IN ('1', '2')");
        assertThatThrownBy(FlywayConfigTests::start).isInstanceOf(FlywayException.class);
    }

    private static void start() {
        new FlywayConfig("classpath:db/migration", MYSQL.getJdbcUrl(), "root", MYSQL.getPassword()).flyway();
    }

    private static void execute(String sql) throws SQLException {
        String server = MYSQL.getJdbcUrl().replace("/PBL6", "/mysql");
        try (Connection connection = DriverManager.getConnection(server, "root", MYSQL.getPassword());
             Statement statement = connection.createStatement()) {
            statement.executeUpdate(sql);
        }
    }
}
