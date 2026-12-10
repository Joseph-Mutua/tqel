package dev.tqel.qa;

import java.sql.DriverManager;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import static org.junit.jupiter.api.Assertions.assertEquals;

@Tag("testcontainers")
@Testcontainers
class PostgresContainerIT {
  @Container
  static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

  @Test void databaseSupportsExactDecimalPrecision() throws Exception {
    try (var connection = DriverManager.getConnection(
         postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
         var statement = connection.createStatement()) {
      try (var result = statement.executeQuery("SELECT CAST(10.10 AS NUMERIC(19,2)) + CAST(0.20 AS NUMERIC(19,2))")) {
        result.next();
        assertEquals("10.30", result.getBigDecimal(1).toPlainString());
      }
    }
  }
}
