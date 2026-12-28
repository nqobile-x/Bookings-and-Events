package io.github.nqobilex.bookings.business;

import io.github.nqobilex.bookings.AppTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DatabaseLoginTest extends AppTest {

    @Autowired
    JdbcClient jdbc;

    @Test
    void theAppRefusesALoginThatSkipsTheRules() {
        assertThatCode(() -> BusinessConfig.checkDatabaseLogin(jdbc)).doesNotThrowAnyException();
        assertThatThrownBy(() -> BusinessConfig.checkDatabaseLogin(data.superuser)).hasMessageContaining("superuser");
    }
}
