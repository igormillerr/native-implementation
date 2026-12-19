package org.example;

import java.lang.foreign.Arena;
import java.lang.foreign.SymbolLookup;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class DemoTest {
    private final Path path = Path.of(System.getProperty("example.library"));

    @Test
    void exampleLibraryExportsExpectedFunctions() {
        try (var arena = Arena.ofConfined()) {
            var library = SymbolLookup.libraryLookup(path, arena);
            for (String name : new String[]{
                    "calculate", "identity64", "half", "ascii_length", "store_value", "read_value"}) {
                assertTrue(library.find(name).isPresent(), name);
            }
        }
    }
}
