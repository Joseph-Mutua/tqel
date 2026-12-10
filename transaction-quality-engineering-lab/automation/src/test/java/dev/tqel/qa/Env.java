package dev.tqel.qa;

public final class Env {
  private Env() {}
  public static String get(String name, String fallback) {
    String value = System.getenv(name);
    return value == null || value.isBlank() ? fallback : value;
  }
  public static String baseUrl() { return get("BASE_URL", "http://localhost:8080"); }
  public static String elasticUrl() { return get("ELASTIC_URL", "http://localhost:9200"); }
}
