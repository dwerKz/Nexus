package ro.tuc.ds2026;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@EnabledIfEnvironmentVariable(named = "MIGRATION_TEST_DB_URL", matches = ".+")
@SpringBootTest(properties = {
        "spring.datasource.url=${MIGRATION_TEST_DB_URL}",
        "spring.datasource.username=${MIGRATION_TEST_DB_USER:postgres}",
        "spring.datasource.password=${MIGRATION_TEST_DB_PASSWORD:postgres}",
        "spring.flyway.enabled=${MIGRATION_TEST_FLYWAY:true}",
        "spring.jpa.hibernate.ddl-auto=${MIGRATION_TEST_DDL:validate}",
        "ingest.enabled=false",
        "sync.broker.password=test",
        "data.broker.password=test",
        "monitoring.offline-check-ms=3600000"
})
class MigrationValidationTest {
    @Autowired
    DataSource dataSource;

    @Test
    void theMigrationsApplyAndTheSchemaMatchesTheEntities() throws Exception {
        boolean flyway = Boolean.parseBoolean(System.getenv().getOrDefault("MIGRATION_TEST_FLYWAY", "true"));
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            try (ResultSet tables = statement.executeQuery(
                    "select count(*) from information_schema.tables where table_schema = 'public'")) {
                tables.next();
                assertTrue(tables.getInt(1) > 0);
            }
            if (flyway) {
                try (ResultSet history = statement.executeQuery(
                        "select count(*) from flyway_schema_history where success")) {
                    history.next();
                    assertTrue(history.getInt(1) > 0);
                }
            }
        }
    }
}
