package org.example;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;

public final class Native {

    private Native() {
    }

    public static <T> T load(String library, Class<T> api) {
        if (!api.isInterface()) {
            throw new IllegalArgumentException("Ожидался интерфейс: " + api.getName());
        }

        SymbolLookup symbols;
        try {
            symbols = SymbolLookup.libraryLookup(library, Arena.ofAuto());
        } catch (IllegalArgumentException | UnsatisfiedLinkError e) {
            throw new IllegalArgumentException("Не удалось загрузить библиотеку " + library, e);
        }

        Map<Method, Function> functions = new HashMap<>();
        for (Method method : api.getMethods()) {
            if (!Modifier.isStatic(method.getModifiers())) {
                functions.put(method, bind(method, symbols, library));
            }
        }

        Object proxy = Proxy.newProxyInstance(
                api.getClassLoader(),
                new Class<?>[]{api},
                (self, method, args) -> {
                    if (method.getDeclaringClass() == Object.class) {
                        return switch (method.getName()) {
                            case "equals" -> self == args[0];
                            case "hashCode" -> System.identityHashCode(self);
                            case "toString" -> api.getName() + " (" + library + ")";
                            default -> throw new AssertionError(method);
                        };
                    }
                    return functions.get(method).invoke(args);
                });
        return api.cast(proxy);
    }

    private static Function bind(Method method, SymbolLookup symbols, String library) {
        Class<?>[] types = method.getParameterTypes();
        ValueLayout[] parameters = new ValueLayout[types.length];
        boolean hasStrings = false;

        for (int i = 0; i < types.length; i++) {
            if (types[i] == String.class) {
                parameters[i] = ValueLayout.ADDRESS;
                hasStrings = true;
            } else {
                parameters[i] = numericLayout(types[i], method);
            }
        }

        Class<?> result = method.getReturnType();
        FunctionDescriptor signature = result == void.class
                ? FunctionDescriptor.ofVoid(parameters)
                : FunctionDescriptor.of(numericLayout(result, method), parameters);

        NativeName annotation = method.getAnnotation(NativeName.class);
        String name = annotation == null ? method.getName() : annotation.value();

        var address = symbols.find(name).orElseThrow(() ->
                new IllegalArgumentException("Функция " + name + " не найдена в библиотеке " + library));
        MethodHandle handle = Linker.nativeLinker().downcallHandle(address, signature);

        return new Function(handle, hasStrings);
    }

    private static ValueLayout numericLayout(Class<?> type, Method method) {
        if (type == int.class) {
            return ValueLayout.JAVA_INT;
        }

        if (type == long.class) {
            return ValueLayout.JAVA_LONG;
        }

        if (type == float.class) {
            return ValueLayout.JAVA_FLOAT;
        }

        if (type == double.class) {
            return ValueLayout.JAVA_DOUBLE;
        }

        throw new IllegalArgumentException("Неподдерживаемый тип " + type.getTypeName() + " в " + method);
    }

    private record Function(MethodHandle handle, boolean hasStrings) {
        Object invoke(Object[] args) throws Throwable {
            if (args == null) {
                return handle.invokeWithArguments();
            }

            if (!hasStrings) {
                return handle.invokeWithArguments(args);
            }

            try (Arena arena = Arena.ofConfined()) {
                for (int i = 0; i < args.length; i++) {
                    if (args[i] == null) {
                        throw new IllegalArgumentException("Строка не может быть null");
                    }

                    if (args[i] instanceof String text) {
                        if (text.chars().anyMatch(c -> c == 0 || c > 127)) {
                            throw new IllegalArgumentException("Ожидалась ASCII-строка без нулевых символов");
                        }
                        args[i] = arena.allocateFrom(text);
                    }
                }
                return handle.invokeWithArguments(args);
            }
        }
    }
}
