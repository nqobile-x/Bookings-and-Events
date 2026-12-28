package io.github.nqobilex.bookings.today;

import io.github.nqobilex.bookings.business.CurrentBusiness;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;

/** Today's sessions in order. Shows the core tables working; step 2 turns it into the real page. */
@Controller
class TodayPage {

    private final JdbcClient jdbc;
    private final Clock clock;

    TodayPage(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @GetMapping("/app/today")
    @Transactional(readOnly = true)
    public String today(Model model) {
        var business = CurrentBusiness.get();
        var day = LocalDate.now(clock.withZone(business.timeZone()));
        var stops = jdbc.sql("""
                        SELECT lower(s.during) AS starts, o.name, p.address
                          FROM session s
                          JOIN offering o ON o.business_id = s.business_id AND o.id = s.offering_id
                          LEFT JOIN place p ON p.business_id = s.business_id AND p.id = s.place_id
                         WHERE s.business_id = ? AND s.status = 'open' AND s.during && tstzrange(?, ?)
                         ORDER BY lower(s.during), s.id""")
                .params(business.businessId(), day.atStartOfDay(business.timeZone()).toOffsetDateTime(),
                        day.plusDays(1).atStartOfDay(business.timeZone()).toOffsetDateTime())
                .query((row, n) -> new Stop(row.getObject("starts", OffsetDateTime.class)
                        .atZoneSameInstant(business.timeZone()), row.getString("name"), row.getString("address")))
                .list();
        model.addAttribute("day", day);
        model.addAttribute("stops", stops);
        return "today";
    }

    record Stop(ZonedDateTime starts, String name, String address) {
    }
}
