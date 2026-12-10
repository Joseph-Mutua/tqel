package dev.tqel.demo;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RiskRulesTest {
  @Test void belowThresholdCompletes() {
    assertEquals("COMPLETED", RiskRules.decide(new BigDecimal("9999.99")));
  }
  @Test void boundaryRequiresReview() {
    assertEquals("REVIEW", RiskRules.decide(new BigDecimal("10000.00")));
  }
  @Test void invalidAmountRejected() {
    assertThrows(IllegalArgumentException.class, () -> RiskRules.decide(BigDecimal.ZERO));
  }
}
