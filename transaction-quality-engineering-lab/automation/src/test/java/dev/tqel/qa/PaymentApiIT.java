package dev.tqel.qa;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Tag;
import static io.restassured.RestAssured.given;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

@Tag("api")
class PaymentApiIT {
  private final PaymentClient api = new PaymentClient();

  @Test void normalPaymentEventuallyCompletes() {
    String id = api.createUnique(new BigDecimal("125.50"))
      .then().statusCode(202).body("status", equalTo("PENDING"))
      .body(matchesJsonSchemaInClasspath("schemas/payment.json"))
      .extract().path("id");
    await().atMost(Duration.ofSeconds(40)).pollInterval(Duration.ofMillis(350))
      .untilAsserted(() -> api.get(id).then().statusCode(200)
        .body("status", equalTo("COMPLETED")));
  }

  @Test void largePaymentRequiresReview() {
    String id = api.createUnique(new BigDecimal("12500.00"))
      .then().statusCode(202).extract().path("id");
    await().atMost(Duration.ofSeconds(40))
      .untilAsserted(() -> api.get(id).then().body("status", equalTo("REVIEW")));
  }

  @Test void idempotencyKeyDoesNotDuplicatePayment() {
    String key = UUID.randomUUID().toString();
    String reference = "QA-" + UUID.randomUUID();
    var first = api.create(reference, new BigDecimal("350.00"), key).then().statusCode(202).extract().path("id");
    var again = api.create(reference, new BigDecimal("350.00"), key).then().statusCode(200).extract().path("id");
    assertEquals(first, again);
    api.create(reference, new BigDecimal("351.00"), key).then().statusCode(409);
  }

  @Test void negativeAmountIsRejected() {
    api.createUnique(new BigDecimal("-1.00")).then().statusCode(400);
  }
}
