package com.urlshortener.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class Base62Test {

    @Test
    void encodesKnownValues() {
        assertEquals("0", Base62.encode(0));
        assertEquals("9", Base62.encode(9));
        assertEquals("A", Base62.encode(10));
        assertEquals("a", Base62.encode(36));
        assertEquals("z", Base62.encode(61));
        assertEquals("10", Base62.encode(62));
    }

    @Test
    void roundTrips() {
        long[] values = {0, 1, 61, 62, 3843, 12345, 1_000_000_001L, Long.MAX_VALUE};
        for (long v : values) {
            assertEquals(v, Base62.decode(Base62.encode(v)));
        }
    }

    @Test
    void rejectsBadInput() {
        assertThrows(IllegalArgumentException.class, () -> Base62.encode(-1));
        assertThrows(IllegalArgumentException.class, () -> Base62.decode("ab$"));
        assertThrows(IllegalArgumentException.class, () -> Base62.decode(""));
    }
}
