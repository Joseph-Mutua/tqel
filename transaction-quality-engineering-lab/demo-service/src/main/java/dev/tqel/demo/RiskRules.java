package dev.tqel.demo;

import java.math.BigDecimal;

/** Deterministic toy rule for test education, not a financial crime detection model. */
public final class RiskRules {
  private static final BigDecimal REVIEW_THRESHOLD = new BigDecimal("10000.00");
  private RiskRules() {}
  public static String decide(BigDecimal amount) {
    if (amount == null || amount.signum() <= 0) throw new IllegalArgumentException("Positive amount required");
    return amount.compareTo(REVIEW_THRESHOLD) >= 0 ? "REVIEW" : "COMPLETED";
  }
}
