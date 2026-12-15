package org.example;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;

import static java.lang.foreign.ValueLayout.*;

public final class Native {
    private final Arena arena = Arena.ofAuto();
    private final Map<Method, MethodHandle> functions = new HashMap<>();

    public static <T> T load(String library, Class<T> type) {
        if (!type.isInterface()) {
            throw new IllegalArgumentException("exp interface: " + type.getName());
        }
        var binding = new Native(library, type);
        var proxy = Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, binding::invoke);
        return type.cast(proxy);
    }

    private Native(String library, Class<?> type) {
        var lookup = SymbolLookup.libraryLookup(library, arena);
        var linker = Linker.nativeLinker();
        for (Method method : type.getMethods()) {
            if (!Modifier.isAbstract(method.getModifiers())) continue;

            var annotation = method.getAnnotation(NativeName.class);
            String name = annotation == null ? method.getName() : annotation.value();
            var signature = descriptor(method);
            var address = lookup.find(name).orElseThrow(() ->
                    new IllegalArgumentException("Missing function " + name + " in " + library));
            functions.put(method, linker.downcallHandle(address, signature));
        }
    }

    private static FunctionDescriptor descriptor(Method method) {
        Class<?>[] types = method.getParameterTypes();
        var arguments = new ValueLayout[types.length];
        for (int i = 0; i < types.length; i++) {
            arguments[i] = layout(types[i]);
        }
        Class<?> result = method.getReturnType();
        if (result == void.class) return FunctionDescriptor.ofVoid(arguments);
        return FunctionDescriptor.of(layout(result), arguments);
    }

    private static ValueLayout layout(Class<?> type) {
        if (type == int.class) return JAVA_INT;
        if (type == long.class) return JAVA_LONG;
        if (type == float.class) return JAVA_FLOAT;
        if (type == double.class) return JAVA_DOUBLE;
        throw new IllegalArgumentException("uns type: " + type.getTypeName());
    }

    private Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
        if (method.getDeclaringClass() == Object.class) {
            return switch (method.getName()) {
                case "equals" -> proxy == args[0];
                case "hashCode" -> System.identityHashCode(proxy);
                default -> proxy.getClass().getName();
            };
        }
        if (method.isDefault()) return InvocationHandler.invokeDefault(proxy, method, args);
        return functions.get(method).invokeWithArguments(args);
    }
}
