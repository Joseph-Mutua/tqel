package dev.tqel.qa;

import com.microsoft.playwright.*;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

@Tag("ui")
@EnabledIfEnvironmentVariable(named="RUN_UI", matches="true")
class BrowserUiIT {
  @Test void investigatorCanSeeTransactionStatus() throws Exception {
    String id = new PaymentClient().createUnique(new BigDecimal("125.00"))
      .then().statusCode(202).extract().path("id");
    try (Playwright playwright = Playwright.create()) {
      Browser browser = playwright.chromium().launch();
      BrowserContext context = browser.newContext();
      try {
        Page page = context.newPage();
        page.navigate(Env.baseUrl());
        page.getByLabel("Transaction ID").fill(id);
        page.getByRole(com.microsoft.playwright.options.AriaRole.BUTTON,
          new Page.GetByRoleOptions().setName("Find transaction")).click();
        assertThat(page.getByTestId("transaction-result")).containsText("QA-");
      } catch (Exception failure) {
        Files.createDirectories(Path.of("artifacts"));
        context.pages().get(0).screenshot(new Page.ScreenshotOptions().setPath(
          Path.of("artifacts/ui-failure.png")));
        throw failure;
      } finally {
        context.close();browser.close();
      }
    }
  }
}
