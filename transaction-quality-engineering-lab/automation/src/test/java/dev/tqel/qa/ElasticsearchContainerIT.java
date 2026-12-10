package dev.tqel.qa;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.testcontainers.elasticsearch.ElasticsearchContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import static org.junit.jupiter.api.Assertions.assertEquals;

@Tag("testcontainers")
@Testcontainers
class ElasticsearchContainerIT {
  @Container static ElasticsearchContainer elastic = new ElasticsearchContainer(
    "docker.elastic.co/elasticsearch/elasticsearch:8.17.8")
      .withEnv("xpack.security.enabled", "false")
      .withEnv("ES_JAVA_OPTS", "-Xms512m -Xmx512m");

  @Test void elasticRespondsToHealthQuery() throws Exception {
    HttpRequest request = HttpRequest.newBuilder()
      .uri(URI.create("http://" + elastic.getHttpHostAddress() + "/_cluster/health"))
      .timeout(Duration.ofSeconds(10)).GET().build();
    var response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
    assertEquals(200, response.statusCode());
  }
}
