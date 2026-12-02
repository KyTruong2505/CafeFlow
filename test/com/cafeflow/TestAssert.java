package com.cafeflow;

import java.util.Objects;

public final class TestAssert {
    private TestAssert() {
    }

    public static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    public static void assertFalse(boolean condition, String message) {
        if (condition) {
            throw new AssertionError(message);
        }
    }

    public static void assertEquals(Object expected, Object actual, String message) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(message + " | expected=" + expected + ", actual=" + actual);
        }
    }

    public static void assertEquals(long expected, long actual, String message) {
        if (expected != actual) {
            throw new AssertionError(message + " | expected=" + expected + ", actual=" + actual);
        }
    }

    public static void assertNotNull(Object value, String message) {
        if (value == null) {
            throw new AssertionError(message + " | expected non-null");
        }
    }

    public static void assertThrows(Class<? extends Throwable> expectedType, Runnable action, String message) {
        try {
            action.run();
        } catch (Throwable ex) {
            if (expectedType.isInstance(ex)) {
                return;
            }
            throw new AssertionError(
                    message + " | expected " + expectedType.getSimpleName() + " but caught " + ex.getClass().getSimpleName() + ": " + ex.getMessage(),
                    ex);
        }
        throw new AssertionError(message + " | expected " + expectedType.getSimpleName() + " to be thrown, but nothing was thrown");
    }

    public interface ThrowingRunnable {
        void run() throws Exception;
    }

    public static void assertThrowsChecked(Class<? extends Throwable> expectedType, ThrowingRunnable action, String message) {
        try {
            action.run();
        } catch (Throwable ex) {
            if (expectedType.isInstance(ex)) {
                return;
            }
            throw new AssertionError(
                    message + " | expected " + expectedType.getSimpleName() + " but caught " + ex.getClass().getSimpleName() + ": " + ex.getMessage(),
                    ex);
        }
        throw new AssertionError(message + " | expected " + expectedType.getSimpleName() + " to be thrown, but nothing was thrown");
    }
}
