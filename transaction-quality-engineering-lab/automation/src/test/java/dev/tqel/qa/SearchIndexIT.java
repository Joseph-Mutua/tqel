package dev.tqel.qa;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("search")
class SearchIndexIT {
  @Test void processedPaymentIsRetrievableFromElasticsearch() {
    String id = new PaymentClient().createUnique(new BigDecimal("249.50"))
      .then().statusCode(202).extract().path("id");
    HttpClient http = HttpClient.newHttpClient();
    await().atMost(Duration.ofSeconds(40)).untilAsserted(() -> {
      HttpRequest request = HttpRequest.newBuilder()
        .uri(URI.create(Env.elasticUrl() + "/transactions/_doc/" + id))
        .timeout(Duration.ofSeconds(5)).GET().build();
      HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
      assertTrue(response.statusCode() == 200, "Document not indexed yet: " + response.statusCode());
      assertTrue(response.body().contains("COMPLETED"), "Indexed state incorrect");
    });
  }
}
