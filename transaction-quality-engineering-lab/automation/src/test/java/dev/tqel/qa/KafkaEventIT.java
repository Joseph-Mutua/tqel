package dev.tqel.qa;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Properties;
import java.util.UUID;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("messaging")
class KafkaEventIT {
  @Test void acceptedTransactionEmitsEventWithCorrelationId() {
    Properties props = new Properties();
    props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, Env.get("KAFKA_BOOTSTRAP_SERVERS", "localhost:9094"));
    props.put(ConsumerConfig.GROUP_ID_CONFIG, "qa-observer-" + UUID.randomUUID());
    props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "latest");
    props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
    props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
    try (KafkaConsumer<String,String> consumer = new KafkaConsumer<>(props)) {
      consumer.subscribe(List.of("payments"));
      long assignDeadline = System.nanoTime() + Duration.ofSeconds(20).toNanos();
      while (consumer.assignment().isEmpty() && System.nanoTime() < assignDeadline) {
        consumer.poll(Duration.ofMillis(200));
      }
      assertTrue(!consumer.assignment().isEmpty(), "Kafka consumer could not join group");
      String id = new PaymentClient().createUnique(new BigDecimal("149.00"))
        .then().statusCode(202).extract().path("id");
      boolean found = false;
      long deadline = System.nanoTime() + Duration.ofSeconds(30).toNanos();
      while (!found && System.nanoTime() < deadline) {
        var records = consumer.poll(Duration.ofMillis(500));
        for (var record : records) {
          if (record.key().equals(id) && record.value().equals(id)) found = true;
        }
      }
      assertTrue(found, "Expected payment event with matching key and value: " + id);
    }
  }
}
