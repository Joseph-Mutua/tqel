package dev.tqel.demo;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Digits;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/transactions")
public class PaymentController {
  private final JdbcTemplate db;
  private final KafkaTemplate<String,String> kafka;
  public PaymentController(JdbcTemplate db, KafkaTemplate<String,String> kafka) {
    this.db = db; this.kafka = kafka;
  }

  public record PaymentRequest(
    @NotBlank @Size(max=120) String reference,
    @NotNull @DecimalMin(value="0.01") @Digits(integer=17,fraction=2) BigDecimal amount,
    @NotBlank @Pattern(regexp="[A-Z]{3}") String currency) {}
  public record Payment(UUID id, String reference, BigDecimal amount, String currency, String status) {}

  private List<Payment> findBy(String column, Object value) {
    String sql = "SELECT id, reference, amount, currency, status FROM payments WHERE " + column + " = ?";
    return db.query(sql, (rs, n) -> new Payment(
        rs.getObject("id", UUID.class), rs.getString("reference"),
        rs.getBigDecimal("amount"), rs.getString("currency"), rs.getString("status")), value);
  }

  @PostMapping
  public ResponseEntity<Payment> create(@RequestHeader("Idempotency-Key") String key,
                                        @Valid @RequestBody PaymentRequest request) {
    if (key.isBlank() || key.length() > 120) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    List<Payment> previous = findBy("idempotency_key", key);
    if (!previous.isEmpty()) return replay(previous.get(0), request);
    UUID id = UUID.randomUUID();
    try {
      db.update("INSERT INTO payments(id,reference,idempotency_key,amount,currency,status) VALUES (?,?,?,?,?,?)",
          id, request.reference(), key, request.amount(), request.currency(), "PENDING");
    } catch (DuplicateKeyException duplicate) {
      return replay(findBy("idempotency_key", key).get(0), request);
    }
    // Deliberately simple for the QA lab: in real payments, use a transactional outbox.
    kafka.send("payments", id.toString(), id.toString());
    return ResponseEntity.accepted().body(findBy("id", id).get(0));
  }

  private ResponseEntity<Payment> replay(Payment original, PaymentRequest request) {
    if (!original.reference().equals(request.reference())
        || original.amount().compareTo(request.amount()) != 0
        || !original.currency().equals(request.currency())) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Idempotency key reused with different payload");
    }
    return ResponseEntity.ok(original);
  }

  @GetMapping("/{id}")
  public Payment get(@PathVariable UUID id) {
    return findBy("id", id).stream().findFirst()
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
  }
}
