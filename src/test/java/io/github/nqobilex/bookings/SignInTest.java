package io.github.nqobilex.bookings;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpSession;

import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

class SignInTest extends AppTest {

    @ParameterizedTest
    @ValueSource(strings = {"/app/today", "/app/setup/areas", "/anything-else", "/actuator/env"})
    void strangersAreSentToSignIn(String page) {
        assertThat(app.get().uri(page)).hasStatus3xxRedirection().redirectedUrl().isEqualTo("/sign-in");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/", "/sign-in", "/app.css", "/actuator/health"})
    void openPagesOpen(String page) {
        assertThat(app.get().uri(page)).hasStatusOk();
    }

    @Test
    void aPasswordAloneOpensNothing() {
        var owner = data.owner();
        var session = new MockHttpSession();
        password(session, owner.email(), TestData.PASSWORD, "10.0.0.2");

        assertThat(app.get().uri("/app/today").session(session)).hasStatus3xxRedirection();
        assertThat(app.get().uri("/app/setup/areas").session(session)).hasStatus3xxRedirection();
    }

    @Test
    void aPasswordAndACodeOpenTheApp() {
        assertThat(app.get().uri("/app/today").session(signIn(data.owner()))).hasStatusOk();
    }

    @Test
    void aCodeWithoutAPasswordIsRefused() {
        var owner = data.owner();
        signIn(owner);
        assertThat(code(new MockHttpSession(), mailbox.newestCodeFor(owner.email()))).isNotEqualTo("/app/today");
    }

    @Test
    void someoneElsesCodeIsRefused() {
        var me = data.owner();
        var other = data.owner();
        var mine = new MockHttpSession();
        password(mine, me.email(), TestData.PASSWORD, "10.0.0.3");
        password(new MockHttpSession(), other.email(), TestData.PASSWORD, "10.0.0.3");

        assertThat(code(mine, mailbox.newestCodeFor(other.email()))).isEqualTo("/sign-in/code?wrong");
        assertThat(app.get().uri("/app/today").session(mine)).hasStatus3xxRedirection();
    }

    @Test
    void aCodeWorksOnce() {
        var owner = data.owner();
        signIn(owner);
        var used = mailbox.newestCodeFor(owner.email());
        var second = new MockHttpSession();
        password(second, owner.email(), TestData.PASSWORD, "10.0.0.4");

        assertThat(code(second, used)).isEqualTo("/sign-in/code?wrong");
    }

    @Test
    void anExpiredCodeIsRefused() {
        var owner = data.owner();
        var session = new MockHttpSession();
        password(session, owner.email(), TestData.PASSWORD, "10.0.0.5");
        data.superuser.sql("UPDATE sign_in_code SET expires_at = now() - interval '1 second' WHERE user_id = ?")
                .param(owner.id()).update();

        assertThat(code(session, mailbox.newestCodeFor(owner.email()))).isEqualTo("/sign-in/code?wrong");
    }

    @Test
    void fiveWrongCodesKillTheCode() {
        var owner = data.owner();
        var session = new MockHttpSession();
        password(session, owner.email(), TestData.PASSWORD, "10.0.0.6");
        IntStream.range(0, 5).forEach(i -> assertThat(code(session, "not-it")).isEqualTo("/sign-in/code?wrong"));

        assertThat(code(session, mailbox.newestCodeFor(owner.email()))).isEqualTo("/sign-in/code?wrong");
    }

    @Test
    void onlyFiveCodesAnHourAreSent() {
        var owner = data.owner();
        var session = new MockHttpSession();
        password(session, owner.email(), TestData.PASSWORD, "10.0.0.7");
        for (int i = 0; i < 9; i++) {
            assertThat(app.post().uri("/sign-in/code/new").session(session).with(csrf()))
                    .redirectedUrl().isEqualTo("/sign-in/code?sent");
        }
        assertThat(mailbox.codesFor(owner.email())).hasSize(5);
    }

    @Test
    void strangersCantHaveCodesSent() {
        var owner = data.owner();
        app.post().uri("/sign-in/code/new").with(csrf()).param("username", owner.email()).exchange();
        assertThat(mailbox.codesFor(owner.email())).isEmpty();
    }

    @Test
    void guessingIsStoppedButOnlyFromThatAddress() {
        var owner = data.owner();
        for (int i = 0; i < 10; i++) {
            assertThat(password(new MockHttpSession(), owner.email(), "wrong", "10.0.0.8")).isEqualTo("/sign-in?error");
        }
        assertThat(password(new MockHttpSession(), owner.email(), TestData.PASSWORD, "10.0.0.8"))
                .isEqualTo("/sign-in?error");
        assertThat(password(new MockHttpSession(), owner.email(), TestData.PASSWORD, "10.0.0.9"))
                .isEqualTo("/sign-in/code");
    }

    @Test
    void unknownPeopleAndWrongPasswordsLookTheSame() {
        assertThat(password(new MockHttpSession(), "nobody@example.com", "x", "10.0.0.10"))
                .isEqualTo(password(new MockHttpSession(), data.owner().email(), "x", "10.0.0.10"))
                .isEqualTo("/sign-in?error");
    }

    @Test
    void formsNeedTheirSecretToken() {
        var session = signIn(data.owner());
        assertThat(app.post().uri("/app/setup/areas").session(session).param("name", "North")).hasStatus(403);
    }

    @Test
    void pagesCarryStrictRules() {
        assertThat(app.get().uri("/sign-in")).headers()
                .hasHeaderSatisfying("Content-Security-Policy", v -> assertThat(v.getFirst())
                        .contains("default-src 'none'").contains("frame-ancestors 'none'").doesNotContain("unsafe"))
                .hasValue("X-Content-Type-Options", "nosniff")
                .hasValue("Referrer-Policy", "no-referrer")
                .hasValue("Cross-Origin-Resource-Policy", "same-origin")
                .hasValue("Cross-Origin-Opener-Policy", "same-origin")
                .hasValue("Cross-Origin-Embedder-Policy", "require-corp");
    }
}
