package dev.ander507.chalkline.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ModelTest {
    @Test
    void textDropsFormattingAndInvisibleCharactersAndCountsCodePoints() {
        assertEquals("ab", Text.line("a\u00a7\u202e\u0000\nb", 10));
        assertEquals("a\nb", Text.body("a\r\nb", 10));
        assertEquals("\ud83d\ude00", Text.line("\ud83d\ude00\ud83d\ude00", 1));
    }

    @Test
    void boxAndFaceTurnTogether() {
        Box north = Box.of(0, 0, 0, 1, 1, 0.25);
        assertEquals(Box.of(0.75, 0, 0, 1, 1, 1), north.rotated(1));
        assertEquals(Face.EAST, Face.NORTH.rotated(1));
        assertEquals(north, north.rotated(4));
        assertEquals(north, north.mirrored(false, true).mirrored(false, true));
    }

    @Test
    void positionsCoverTheWorldBorderAndNegativeHeights() {
        assertTrue(Marker.validPosition(-Marker.MAX_XZ, -Marker.MAX_Y, Marker.MAX_XZ));
        assertFalse(Marker.validPosition(Marker.MAX_XZ + 1L, 0, 0));
        assertFalse(Marker.validPosition(0, Long.MAX_VALUE, 0));
    }
}
