package dev.tqel.qa;

import java.math.BigDecimal;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;

@Tag("database")
class TransactionDatabaseIT {
  @Test void statusInPostgresMatchesApiOutcome() {
    PaymentClient api = new PaymentClient();
    String id = api.createUnique(new BigDecimal("825.00"))
      .then().statusCode(202).extract().path("id");
    await().atMost(Duration.ofSeconds(40)).untilAsserted(() -> {
      try (var connection = DriverManager.getConnection(
              Env.get("POSTGRES_JDBC_URL", "jdbc:postgresql://localhost:5432/payments"),
              Env.get("POSTGRES_USER", "qa"),
              Env.get("POSTGRES_PASSWORD", "local-only-password"));
           PreparedStatement statement = connection.prepareStatement(
              "SELECT status FROM payments WHERE id = ?")) {
        statement.setObject(1, UUID.fromString(id));
        try (var result = statement.executeQuery()) {
          if (!result.next()) throw new AssertionError("Payment not stored");
          assertEquals("COMPLETED", result.getString(1));
        }
      }
    });
  }
}
