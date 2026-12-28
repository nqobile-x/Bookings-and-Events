package io.github.nqobilex.bookings;

import io.github.nqobilex.bookings.area.Areas;
import io.github.nqobilex.bookings.business.CurrentBusiness;
import io.github.nqobilex.bookings.business.Membership;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

/** One business must never see or change another's data. Add every new page and table's case here. */
class TenantIsolationTest extends AppTest {

    @Autowired
    Areas areas;
    @Autowired
    JdbcClient jdbc;
    @Autowired
    TransactionTemplate transaction;

    /** This finds new tables by itself, so a forgotten rule fails the build. */
    @Test
    void everyBusinessTableHasRowLevelSecurity() {
        var unprotected = data.superuser.sql("""
                SELECT c.relname FROM pg_class c JOIN pg_attribute a ON a.attrelid = c.oid
                 WHERE c.relkind IN ('r', 'p') AND c.relnamespace = 'public'::regnamespace
                   AND a.attname = 'business_id' AND NOT a.attisdropped
                   AND NOT (c.relrowsecurity AND c.relforcerowsecurity
                            AND EXISTS (SELECT FROM pg_policies p
                                         WHERE p.tablename = c.relname AND p.policyname = 'same_business'))""")
                .query(String.class).list();
        assertThat(unprotected).isEmpty();
        assertThat(businessTables()).contains("booking", "customer", "place").hasSizeGreaterThan(10);
    }

    @Test
    void withNoBusinessSetTheAppSeesNothing() {
        data.areaFor(data.owner(), "North");
        for (var table : businessTables()) {
            assertThat(jdbc.sql("SELECT count(*) FROM " + table).query(Integer.class).single()).as(table).isZero();
        }
        assertThatThrownBy(() -> areas.all()).hasMessageContaining("No business");
    }

    /** Even a query that forgets to name the business only finds its own rows. */
    @Test
    void theDatabaseHidesOtherBusinessesByItself() {
        var a = data.owner();
        var b = data.owner();
        data.areaFor(a, "Belongs to A");
        data.areaFor(b, "Belongs to B");

        List<String> seen = as(b, () -> jdbc.sql("SELECT name FROM area").query(String.class).list());
        assertThat(seen).containsExactly("Belongs to B");
        assertThatThrownBy(() -> as(b, () -> jdbc.sql("INSERT INTO area (business_id, name) VALUES (?, 'x')")
                .param(a.business()).update())).hasMessageContaining("row-level security");
    }

    @Test
    void someoneElsesPageLooksLikeOneThatNeverExisted() {
        var theirs = data.areaFor(data.owner(), "Private name");
        var session = signIn(data.owner());

        var refused = app.get().uri("/app/setup/areas/{id}", theirs).session(session).exchange();
        var missing = app.get().uri("/app/setup/areas/{id}", UUID.randomUUID()).session(session).exchange();
        assertThat(refused).hasStatus(404);
        assertThat(missing).hasStatus(404);
        assertThat(refused).bodyText().doesNotContain("Private name");
    }

    @Test
    void anOwnerSeesAndAddsOnlyTheirOwnAreas() {
        var a = data.owner();
        var b = data.owner();
        data.areaFor(a, "Belongs to A");
        var session = signIn(b);

        assertThat(app.post().uri("/app/setup/areas").session(session).with(csrf())
                .param("name", "New one").param("days", "MONDAY", "FRIDAY")
                .param("businessId", a.business().toString())).hasStatus3xxRedirection();
        assertThat(app.get().uri("/app/setup/areas").session(session)).hasStatusOk().bodyText()
                .contains("New one", "Mon", "Fri").doesNotContain("Belongs to A");
        assertThat(data.superuser.sql("SELECT count(*) FROM audit_log WHERE business_id = ? AND actor = ?")
                .params(b.business(), b.id().toString()).query(Integer.class).single()).isEqualTo(1);
    }

    @Test
    void workersCantOpenSetup() {
        var session = signIn(data.workerFor(data.owner()));
        assertThat(app.get().uri("/app/today").session(session)).hasStatusOk().bodyText().doesNotContain("Areas");
        assertThat(app.get().uri("/app/setup/areas").session(session)).hasStatus(403);
    }

    @Test
    void removingSomeoneWorksAtOnce() {
        var owner = data.owner();
        var session = signIn(owner);
        data.superuser.sql("DELETE FROM membership WHERE user_id = ?").param(owner.id()).update();
        assertThat(app.get().uri("/app/today").session(session)).hasStatus(403);
    }

    @Test
    void anAreaNeedsAName() {
        var session = signIn(data.owner());
        assertThat(app.post().uri("/app/setup/areas").session(session).with(csrf()).param("name", " "))
                .hasStatusOk().bodyText().contains("Give the area a name.");
    }

    private List<String> businessTables() {
        return data.superuser.sql("SELECT table_name FROM information_schema.columns "
                + "WHERE table_schema = 'public' AND column_name = 'business_id'").query(String.class).list();
    }

    private <T> T as(TestData.Person person, java.util.function.Supplier<T> work) {
        var membership = new Membership(person.id(), person.business(), "", ZoneId.of("UTC"), Membership.Role.OWNER);
        return CurrentBusiness.call(membership, () -> transaction.execute(status -> work.get()));
    }
}
