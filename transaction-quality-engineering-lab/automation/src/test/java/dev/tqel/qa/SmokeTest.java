package dev.tqel.qa;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Tag;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;

@Tag("smoke")
class SmokeTest {
  @Test void healthIsUp() {
    given().baseUri(Env.baseUrl()).when().get("/actuator/health")
      .then().statusCode(200).body("status", equalTo("UP"));
  }
}
