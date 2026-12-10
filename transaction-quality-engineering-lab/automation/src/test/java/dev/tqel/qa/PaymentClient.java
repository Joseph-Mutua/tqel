package dev.tqel.qa;

import io.restassured.http.ContentType;
import io.restassured.response.Response;
import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import static io.restassured.RestAssured.given;

public final class PaymentClient {
  public Response create(String reference, BigDecimal amount, String key) {
    return given().baseUri(Env.baseUrl()).contentType(ContentType.JSON)
      .header("Idempotency-Key", key)
      .body(Map.of("reference", reference, "amount", amount, "currency", "KES"))
      .when().post("/api/transactions");
  }
  public Response createUnique(BigDecimal amount) {
    return create("QA-" + UUID.randomUUID(), amount, UUID.randomUUID().toString());
  }
  public Response get(String id) {
    return given().baseUri(Env.baseUrl()).when().get("/api/transactions/{id}", id);
  }
}
