package org.example;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.SymbolLookup;
import java.nio.file.Path;

import static java.lang.foreign.ValueLayout.*;

public class Main {
    public static void main(String[] args) throws Throwable {
        Path path = Path.of(System.getProperty("example.library"));
        System.out.println("Тестовая библиотека: " + path);

        try (var arena = Arena.ofConfined()) {
            var library = SymbolLookup.libraryLookup(path, arena);
            var address = library.find("calculate").orElseThrow();

            var signature = FunctionDescriptor.of(JAVA_DOUBLE, JAVA_INT, JAVA_DOUBLE, JAVA_FLOAT);
            var calculate = Linker.nativeLinker().downcallHandle(address, signature);

            double result = (double) calculate.invokeExact(2, 3.5, 4.0f);
            System.out.println("calculate(2, 3.5, 4.0f) = " + result);
        }
    }
}
