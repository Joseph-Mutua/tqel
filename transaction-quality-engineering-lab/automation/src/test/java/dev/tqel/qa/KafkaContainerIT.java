package dev.tqel.qa;

import java.time.Duration;
import java.util.Properties;
import java.util.UUID;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.NewTopic;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("testcontainers")
@Testcontainers
class KafkaContainerIT {
  @Container static KafkaContainer kafka = new KafkaContainer("apache/kafka-native:3.9.1");
  @Test void brokerCanCreateSyntheticTestTopic() throws Exception {
    Properties props = new Properties();
    props.put("bootstrap.servers", kafka.getBootstrapServers());
    try (AdminClient admin = AdminClient.create(props)) {
      String topic = "qa-" + UUID.randomUUID();
      admin.createTopics(java.util.List.of(new NewTopic(topic, 1, (short) 1)))
        .all().get();
      assertTrue(admin.listTopics().names().get().contains(topic));
    }
  }
}
