package io.github.nqobilex.bookings.area;

import java.time.DayOfWeek;
import java.util.List;
import java.util.UUID;

/** A part of the city, and the days the crew works there. */
public record Area(UUID id, String name, List<DayOfWeek> days) {
}
