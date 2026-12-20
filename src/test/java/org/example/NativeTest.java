package org.example;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NativeTest {
    private static final String EXAMPLE = System.getProperty("example.library");

    interface Example {
        double calculate(int a, double b, float c);
        long identity64(long value);
        float half(float value);
        void store_value(int value);
        int read_value();
    }

    interface LibC {
        @NativeName("abs")
        int absoluteValue(int value);
    }

    @Test
    void callsFuncWithDiffNumTypes() {
        var example = Native.load(EXAMPLE, Example.class);

        assertEquals(16.0, example.calculate(2, 3.5, 4.0f));
        assertEquals(5_000_000_000L, example.identity64(5_000_000_000L));
        assertEquals(-1.25f, example.half(-2.5f));
    }

    @Test
    void altCallsBTwoLibraries() {
        String systemLibrary = System.getProperty("os.name").startsWith("Mac")
                ? "libSystem.B.dylib" : "libc.so.6";
        var example = Native.load(EXAMPLE, Example.class);
        var libc = Native.load(systemLibrary, LibC.class);

        for (int value : new int[]{7, -15}) {
            example.store_value(value);
            assertEquals(42, libc.absoluteValue(-42));
            assertEquals(value, example.read_value());
        }
    }

    @Test
    void rejectsMissLib() {
        String missing = EXAMPLE + ".missing";
        var error = assertThrows(IllegalArgumentException.class, () -> Native.load(missing, Example.class));
        assertTrue(error.getMessage().contains(missing));
    }

    @Test
    void rejectsMissFDuringLoad() {
        interface Incomplete {
            int read_value();
            int missing_function();
        }

        var error = assertThrows(IllegalArgumentException.class, () -> Native.load(EXAMPLE, Incomplete.class));
        assertTrue(error.getMessage().contains("missing_function"));
    }

    @Test
    void rejectsUnsArg() {
        interface BadArgument {
            void store_value(boolean value);
        }

        var error = assertThrows(IllegalArgumentException.class, () -> Native.load(EXAMPLE, BadArgument.class));
        assertTrue(error.getMessage().contains("boolean"));
    }

    @Test
    void rejectsUnsReturnT() {
        interface BadResult {
            String read_value();
        }

        var error = assertThrows(IllegalArgumentException.class, () -> Native.load(EXAMPLE, BadResult.class));
        assertTrue(error.getMessage().contains("String"));
    }
}
