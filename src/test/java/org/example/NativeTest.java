package org.example;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NativeTest {
    private static final String EXAMPLE = System.getProperty("example.library");
    private static final boolean MAC = System.getProperty("os.name").startsWith("Mac");

    interface ExampleLibrary {
        double calculate(int a, double b, float c);
        long identity64(long value);
        float half(float value);

        @NativeName("store_value")
        void store(int value);

        @NativeName("read_value")
        int read();

        @NativeName("ascii_length")
        long length(String text);
    }

    interface StandardLibrary {
        int abs(int value);

        @NativeName("getpid")
        int getProcessId();
    }

    interface MathLibrary {
        double sqrt(double value);
    }

    @Test
    void callsMultipleLibrariesRepeatedly() {
        var example = Native.load(EXAMPLE, ExampleLibrary.class);
        var libc = Native.load(MAC ? "/usr/lib/libSystem.B.dylib" : "libc.so.6", StandardLibrary.class);
        var math = Native.load(MAC ? "/usr/lib/libSystem.B.dylib" : "libm.so.6", MathLibrary.class);

        assertEquals(42, libc.abs(-42));
        assertEquals(4.0, math.sqrt(16.0));
        assertEquals(16.0, example.calculate(2, 3.5, 4.0f));
        assertEquals(ProcessHandle.current().pid(), libc.getProcessId());
        assertEquals(9.0, math.sqrt(81.0));
        assertEquals(1.0, example.calculate(4, -1.5, 2.0f));
    }

    @Test
    void preservesNumericTypes() {
        var example = Native.load(EXAMPLE, ExampleLibrary.class);
        assertEquals(5_000_000_000L, example.identity64(5_000_000_000L));
        assertEquals(-1.25f, example.half(-2.5f));
    }

    @Test
    void writesAndReadsNativeState() {
        var example = Native.load(EXAMPLE, ExampleLibrary.class);
        example.store(123);
        assertEquals(123, example.read());
        example.store(-17);
        assertEquals(-17, example.read());
    }

    @Test
    void passesNullTerminatedAscii() {
        var example = Native.load(EXAMPLE, ExampleLibrary.class);
        assertEquals(5L, example.length("Hello"));
        assertEquals(0L, example.length(""));
    }

    @Test
    void rejectsInvalidStrings() {
        var example = Native.load(EXAMPLE, ExampleLibrary.class);
        assertThrows(IllegalArgumentException.class, () -> example.length("a\0b"));
        assertThrows(IllegalArgumentException.class, () -> example.length("Привет"));
        assertThrows(IllegalArgumentException.class, () -> example.length(null));
    }

    @Test
    void reportsMissingLibrary() {
        String missing = EXAMPLE + ".missing";
        var error = assertThrows(IllegalArgumentException.class, () -> Native.load(missing, ExampleLibrary.class));
        assertTrue(error.getMessage().contains(missing));
    }

    @Test
    void reportsMissingSymbolAtLoadTime() {
        interface MissingFunction {
            @NativeName("missing_function")
            int missing();
        }

        var error = assertThrows(IllegalArgumentException.class, () -> Native.load(EXAMPLE, MissingFunction.class));
        assertTrue(error.getMessage().contains("missing_function"));
        assertTrue(error.getMessage().contains(EXAMPLE));
    }

    @Test
    void rejectsUnsupportedParameter() {
        interface InvalidParameter {
            float half(boolean value);
        }

        var error = assertThrows(IllegalArgumentException.class, () -> Native.load(EXAMPLE, InvalidParameter.class));
        assertTrue(error.getMessage().contains("boolean"));
    }

    @Test
    void rejectsStringReturnType() {
        interface InvalidResult {
            String read_value();
        }
        var error = assertThrows(IllegalArgumentException.class,
                () -> Native.load(EXAMPLE, InvalidResult.class));
        assertTrue(error.getMessage().contains("String"));
    }
}
