package dev.tqel.demo;

import tools.jackson.databind.json.JsonMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class PaymentConsumer {
  private final JdbcTemplate db;
  private final JsonMapper json;
  private final HttpClient http = HttpClient.newBuilder()
      .connectTimeout(Duration.ofSeconds(3)).build();
  private final String elastic;
  public PaymentConsumer(JdbcTemplate db, JsonMapper json,
                         @Value("${app.elastic-url}") String elastic) {
    this.db = db; this.json = json; this.elastic = elastic;
  }

  @KafkaListener(topics = "payments", groupId = "demo-payment-processor")
  public void process(String idString) throws Exception {
    UUID id = UUID.fromString(idString);
    var rows = db.queryForList("SELECT reference, amount, currency FROM payments WHERE id = ?", id);
    if (rows.isEmpty()) throw new IllegalStateException("Missing transaction " + id);
    Map<String,Object> row = rows.get(0);
    java.math.BigDecimal amount = (java.math.BigDecimal) row.get("amount");
    String status = RiskRules.decide(amount);
    db.update("UPDATE payments SET status = ?, updated_at = now() WHERE id = ?", status, id);
    String body = json.writeValueAsString(Map.of("id", id.toString(),
        "reference", row.get("reference"), "amount", amount,
        "currency", row.get("currency"), "status", status));
    HttpRequest request = HttpRequest.newBuilder()
        .uri(URI.create(elastic + "/transactions/_doc/" + id))
        .timeout(Duration.ofSeconds(5))
        .header("Content-Type", "application/json")
        .PUT(HttpRequest.BodyPublishers.ofString(body)).build();
    HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
    if (response.statusCode() / 100 != 2) throw new IllegalStateException(
        "Indexing failed: " + response.statusCode() + " " + response.body());
  }
}
