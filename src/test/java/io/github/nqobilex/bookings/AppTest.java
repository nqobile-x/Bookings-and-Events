package io.github.nqobilex.bookings;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

/** The whole app against a real database. Extend this for a new feature's tests. */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestSetup.class, TestData.class})
@ContextConfiguration(initializers = TestSetup.Database.class)
public abstract class AppTest {

    @Autowired
    protected MockMvcTester app;
    @Autowired
    protected TestData data;
    @Autowired
    protected TestSetup.Mailbox mailbox;

    protected MockHttpSession signIn(TestData.Person person) {
        var session = new MockHttpSession();
        assertThat(password(session, person.email(), TestData.PASSWORD, "10.0.0.1")).isEqualTo("/sign-in/code");
        assertThat(code(session, mailbox.newestCodeFor(person.email()))).isEqualTo("/app/today");
        return session;
    }

    protected String password(MockHttpSession session, String email, String password, String ip) {
        return app.post().uri("/sign-in").session(session).with(csrf()).with(from(ip))
                .param("email", email).param("password", password).exchange().getResponse().getRedirectedUrl();
    }

    protected String code(MockHttpSession session, String code) {
        return app.post().uri("/sign-in/code").session(session).with(csrf())
                .param("token", code).exchange().getResponse().getRedirectedUrl();
    }

    private static RequestPostProcessor from(String ip) {
        return request -> {
            request.setRemoteAddr(ip);
            return request;
        };
    }
}
