package dev.tqel.qa;

import java.io.IOException;
import java.time.Duration;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import us.abstracta.jmeter.javadsl.core.TestPlanStats;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static us.abstracta.jmeter.javadsl.JmeterDsl.*;

@Tag("performance")
@EnabledIfEnvironmentVariable(named="RUN_PERFORMANCE", matches="true")
class PaymentPerformanceIT {
  @Test void healthEndpointMeetsIllustrativeLatencyObjective() throws IOException {
    TestPlanStats stats = testPlan(
      httpDefaults().connectionTimeout(Duration.ofSeconds(3))
        .responseTimeout(Duration.ofSeconds(5)),
      threadGroup(5, 20,
        httpSampler("health", Env.baseUrl() + "/actuator/health")),
      jtlWriter("target/jmeter-results")
    ).run();
    assertTrue(stats.overall().sampleTimePercentile99().compareTo(Duration.ofSeconds(2)) < 0);
  }
}
