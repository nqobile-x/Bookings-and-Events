package io.github.nqobilex.bookings;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.AriaRole;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ContextConfiguration;

import java.nio.file.Path;
import java.util.ArrayList;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A real browser on a phone-sized screen. Runs with: mvnw verify -Pbrowser */
@Tag("browser")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({TestSetup.class, TestData.class})
@ContextConfiguration(initializers = TestSetup.Database.class)
class BrowserTest {

    @LocalServerPort
    int port;
    @Autowired
    TestData data;
    @Autowired
    TestSetup.Mailbox mailbox;

    @Test
    void anOwnerSignsInAddsAnAreaAndSignsOut() {
        var owner = data.owner();
        try (var playwright = Playwright.create(); var browser = playwright.chromium().launch()) {
            var page = browser.newPage(new com.microsoft.playwright.Browser.NewPageOptions().setViewportSize(390, 844));
            var complaints = new ArrayList<String>();
            page.onConsoleMessage(message -> complaints.add(message.text()));
            page.onPageError(complaints::add);

            page.navigate("http://localhost:" + port + "/");
            picture(page, "home");
            page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Sign in")).click();
            page.getByLabel("Email").fill(owner.email());
            page.getByLabel("Password").fill(TestData.PASSWORD);
            picture(page, "sign-in");
            var before = sessionId(page);
            page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Sign in")).click();

            assertThat(page.getByLabel("Code from your email")).isFocused();
            var afterPassword = sessionId(page);
            assertNotEquals(before, afterPassword, "a new session after the password");
            page.getByLabel("Code from your email").fill(mailbox.newestCodeFor(owner.email()));
            picture(page, "code");
            page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Finish signing in")).click();

            assertThat(page.getByText("Nothing is booked today.")).isVisible();
            assertNotEquals(afterPassword, sessionId(page), "a new session after the code");
            page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Areas")).click();
            page.getByLabel("Name").fill("North");
            page.getByLabel("Tuesday").check();
            page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Add area")).click();
            assertThat(page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("North"))).isVisible();
            picture(page, "areas");

            page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Sign out")).click();
            assertThat(page.getByText("You're signed out.")).isVisible();
            page.navigate("http://localhost:" + port + "/app/today");
            assertThat(page).hasURL("http://localhost:" + port + "/sign-in");
            assertEquals(new ArrayList<>(), complaints);
        }
    }

    /** Also checks that scripts can't read the cookie and that it only travels over a safe connection. */
    private static String sessionId(Page page) {
        var cookie = page.context().cookies().stream().filter(c -> c.name.equals("sid")).findFirst().orElseThrow();
        assertTrue(cookie.httpOnly && cookie.secure, "cookie is protected");
        return cookie.value;
    }

    private static void picture(Page page, String name) {
        page.screenshot(new Page.ScreenshotOptions().setPath(Path.of("target/pictures", name + ".png")).setFullPage(true));
    }
}
