package br.com.marcai.marcai.appointment;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Lógica pura (sem banco) que calcula os horários livres. Por ser pura, é fácil de testar. */
public final class SlotCalculator {

    public record Interval(Instant start, Instant end) {}

    private SlotCalculator() {}

    public static List<Instant> freeSlots(Instant open, Instant close, int durationMinutes, int stepMinutes,
                                          List<Interval> busy, Instant now) {
        List<Instant> slots = new ArrayList<>();
        Duration duration = Duration.ofMinutes(durationMinutes);
        Duration step = Duration.ofMinutes(stepMinutes);

        Instant cursor = open;
        while (!cursor.plus(duration).isAfter(close)) {
            Instant start = cursor;
            Instant end = start.plus(duration);
            cursor = cursor.plus(step);

            if (start.isBefore(now)) continue; // não oferece horário que já passou

            boolean clash = false;
            for (Interval b : busy) {
                if (start.isBefore(b.end()) && end.isAfter(b.start())) {
                    clash = true;
                    break;
                }
            }
            if (!clash) slots.add(start);
        }
        return slots;
    }
}
