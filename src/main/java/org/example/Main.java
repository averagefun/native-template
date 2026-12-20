package org.example;

public class Main {
    interface Example {
        double calculate(int a, double b, float c);
    }

    interface LibC {
        @NativeName("abs")
        int absoluteValue(int value);
    }

    public static void main(String[] args) {
        String systemLibrary = System.getProperty("os.name").startsWith("Mac")
                ? "libSystem.B.dylib" : "libc.so.6";
        var example = Native.load(System.getProperty("example.library"), Example.class);
        var libc = Native.load(systemLibrary, LibC.class);

        System.out.println("calculate(2, 3.5, 4.0f) = " + example.calculate(2, 3.5, 4.0f));
        System.out.println("abs(-42) = " + libc.absoluteValue(-42));
    }
}
