package dev.tqel.qa;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("observability")
class MonitoringIT {
  @Test void prometheusEndpointExposesJvmMetrics() {
    String metrics = given().baseUri(Env.baseUrl()).when()
      .get("/actuator/prometheus").then().statusCode(200).extract().asString();
    assertTrue(metrics.contains("jvm_memory_used_bytes"));
  }
}
