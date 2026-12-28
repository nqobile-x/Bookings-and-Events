package io.github.nqobilex.bookings.area;

import io.github.nqobilex.bookings.business.CurrentBusiness;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The pattern for every business table: each query names the business, and row level security
 * checks it again. Copy this when you add the next one.
 */
@Repository
@Transactional
public class Areas {

    private static final RowMapper<Area> AREA = (row, n) -> new Area(row.getObject("id", UUID.class),
            row.getString("name"),
            Arrays.stream((Object[]) row.getArray("weekdays").getArray())
                    .map(day -> DayOfWeek.of(((Number) day).intValue())).toList());

    private final JdbcClient jdbc;

    Areas(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public List<Area> all() {
        return jdbc.sql("SELECT id, name, weekdays FROM area WHERE business_id = ? ORDER BY name, id")
                .param(CurrentBusiness.get().businessId()).query(AREA).list();
    }

    @Transactional(readOnly = true)
    public Optional<Area> find(UUID id) {
        return jdbc.sql("SELECT id, name, weekdays FROM area WHERE business_id = ? AND id = ?")
                .params(CurrentBusiness.get().businessId(), id).query(AREA).optional();
    }

    public UUID add(String name, Collection<DayOfWeek> days) {
        var who = CurrentBusiness.get();
        var weekdays = days.stream().sorted().distinct().map(day -> String.valueOf(day.getValue()))
                .collect(Collectors.joining(",", "{", "}"));
        var id = jdbc.sql("INSERT INTO area (business_id, name, weekdays) VALUES (?, ?, ?::smallint[]) RETURNING id")
                .params(who.businessId(), name, weekdays).query(UUID.class).single();
        jdbc.sql("INSERT INTO audit_log (business_id, actor, action, target_id) VALUES (?, ?, 'area added', ?)")
                .params(who.businessId(), who.userId().toString(), id).update();
        return id;
    }
}
