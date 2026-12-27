package com.ucucraft.utils.util;

/** Where the places of the spawn menu sit: centred in the middle row, with gaps while they fit. */
public final class SpawnMenuSlots {

    public static final int SIZE = 27;
    public static final int MAX = 9;
    private static final int CENTRE = 13;

    private SpawnMenuSlots() {
    }

    public static int[] of(int count) {
        int n = Math.min(count, MAX);
        int[] slots = new int[n];
        // An even count leaves the centre empty.
        boolean even = n % 2 == 0;
        int step = n <= 5 && !even || n == 4 || n == 2 ? 2 : 1;
        for (int i = 0; i < n; i++) {
            int offset = even ? (i < n / 2 ? i - n / 2 : i - n / 2 + 1) : i - n / 2;
            slots[i] = CENTRE + (even && step == 2 ? offset * 2 - Integer.signum(offset) : offset * step);
        }
        return slots;
    }

    /** Which place a slot holds, or -1. */
    public static int indexOf(int count, int slot) {
        int[] slots = of(count);
        for (int i = 0; i < slots.length; i++) if (slots[i] == slot) return i;
        return -1;
    }
}
