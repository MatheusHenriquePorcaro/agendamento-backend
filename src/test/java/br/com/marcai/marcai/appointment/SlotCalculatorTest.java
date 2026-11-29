package br.com.marcai.marcai.appointment;

import static org.junit.jupiter.api.Assertions.assertEquals;

import br.com.marcai.marcai.appointment.SlotCalculator.Interval;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class SlotCalculatorTest {

    private static final Instant OPEN = Instant.parse("2030-01-07T09:00:00Z");
    private static final Instant CLOSE = Instant.parse("2030-01-07T12:00:00Z");
    private static final Instant LONG_AGO = Instant.parse("2020-01-01T00:00:00Z");

    @Test
    void semAgendamentosOfereceTodosOsHorarios() {
        List<Instant> slots = SlotCalculator.freeSlots(OPEN, CLOSE, 60, 30, List.of(), LONG_AGO);
        // 09:00, 09:30, 10:00, 10:30, 11:00 (11:30 + 60min passaria do fechamento)
        assertEquals(5, slots.size());
        assertEquals(Instant.parse("2030-01-07T11:00:00Z"), slots.get(4));
    }

    @Test
    void horarioOcupadoBloqueiaOsQueSobrepoem() {
        Interval busy = new Interval(Instant.parse("2030-01-07T10:00:00Z"), Instant.parse("2030-01-07T11:00:00Z"));
        List<Instant> slots = SlotCalculator.freeSlots(OPEN, CLOSE, 60, 30, List.of(busy), LONG_AGO);
        assertEquals(List.of(Instant.parse("2030-01-07T09:00:00Z"), Instant.parse("2030-01-07T11:00:00Z")), slots);
    }

    @Test
    void naoOfereceHorarioQueJaPassou() {
        Instant now = Instant.parse("2030-01-07T10:15:00Z");
        List<Instant> slots = SlotCalculator.freeSlots(OPEN, CLOSE, 30, 30, List.of(), now);
        assertEquals(Instant.parse("2030-01-07T10:30:00Z"), slots.get(0));
    }
}
