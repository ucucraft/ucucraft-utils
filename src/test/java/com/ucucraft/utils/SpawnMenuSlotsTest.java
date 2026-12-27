package com.ucucraft.utils;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ucucraft.utils.util.SpawnMenuSlots;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class SpawnMenuSlotsTest {

    @Test
    void placesAreCentred() {
        assertArrayEquals(new int[]{13}, SpawnMenuSlots.of(1));
        assertArrayEquals(new int[]{11, 13, 15}, SpawnMenuSlots.of(3));
        assertArrayEquals(new int[]{10, 12, 14, 16}, SpawnMenuSlots.of(4));
        assertArrayEquals(new int[]{9, 11, 13, 15, 17}, SpawnMenuSlots.of(5));
    }

    @Test
    void everyCountStaysInTheMiddleRowWithoutOverlap() {
        for (int n = 0; n <= SpawnMenuSlots.MAX; n++) {
            int[] slots = SpawnMenuSlots.of(n);
            assertEquals(n, Arrays.stream(slots).distinct().count());
            assertTrue(Arrays.stream(slots).allMatch(s -> s >= 9 && s <= 17), n + ": " + Arrays.toString(slots));
            for (int i = 0; i < n; i++) assertEquals(i, SpawnMenuSlots.indexOf(n, slots[i]));
        }
        assertEquals(-1, SpawnMenuSlots.indexOf(5, 10));
        assertEquals(-1, SpawnMenuSlots.indexOf(5, 40));
    }
}
