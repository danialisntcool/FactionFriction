package me.danialisntcool.factionfriction.core;

import me.danialisntcool.factionfriction.core.client.Eye;
import me.danialisntcool.factionfriction.core.model.Clock;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EyeTest {
    private static Eye.Spot look(float yaw, float pitch, double x, double y, double z) {
        return new Eye(0, 0, 0, yaw, pitch, 70).project(x, y, z, 400, 200, 20, 20, 20);
    }

    @Test
    void markersSitWhereTheTargetIs() {
        assertEquals(new Eye.Spot(200, 100, true), look(0, 0, 0, 0, 10));
        assertEquals(new Eye.Spot(200, 100, true), look(90, 0, -10, 0, 0));
        assertEquals(new Eye.Spot(200, 100, true), look(0, 90, 0, -10, 0));
        assertTrue(look(0, 0, -3, 0, 10).x() > 200);
        assertTrue(look(0, 0, 0, 3, 10).y() < 100);
        assertTrue(look(0, 30, 0, 0, 10).y() < 100);
    }

    @Test
    void targetsOutOfViewStayAtTheEdge() {
        for (float yaw = -180; yaw < 180; yaw += 15) {
            for (float pitch = -90; pitch <= 90; pitch += 15) {
                var spot = look(yaw, pitch, 37, -12, 55);
                assertTrue(spot.x() >= 20 && spot.x() <= 380 && spot.y() >= 20 && spot.y() <= 180, spot + " at " + yaw + " " + pitch);
            }
        }
        assertFalse(look(0, 0, 0, 0, -10).inside());
        assertEquals(380, look(0, 0, -10, 0, 1).x());
        assertEquals(20, look(0, 0, 10, 0, 1).x());
    }

    @Test
    void clocksShowHoursOnlyWhenNeeded() {
        assertEquals("0:05", Clock.text(5));
        assertEquals("15:00", Clock.text(900));
        assertEquals("24:00:00", Clock.text(86_400));
        assertEquals("1:01:01", Clock.text(3661));
    }
}
