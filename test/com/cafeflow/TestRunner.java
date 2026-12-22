package com.cafeflow;

import java.util.ArrayList;
import java.util.List;

public final class TestRunner {
    @FunctionalInterface
    public interface TestCase {
        void run() throws Exception;
    }

    private int total = 0;
    private int passed = 0;
    private final List<String> failures = new ArrayList<>();

    public void run(String name, TestCase test) {
        total++;
        try {
            test.run();
            passed++;
            System.out.println("[PASS] " + name);
        } catch (Throwable ex) {
            failures.add(name + " -> " + ex.getMessage());
            System.err.println("[FAIL] " + name);
            ex.printStackTrace(System.err);
        }
    }

    public int printSummaryAndGetExitCode() {
        System.out.println("========================================");
        System.out.println("Test Summary: " + passed + "/" + total + " passed, " + failures.size() + " failed");
        for (String failure : failures) {
            System.err.println("  * " + failure);
        }
        System.out.println("========================================");
        return failures.isEmpty() ? 0 : 1;
    }

    public static void main(String[] args) {
        TestRunner runner = new TestRunner();
        ModelAndUtilTest.runAll(runner);
        CafeStoreTest.runAll(runner);
        FeatureTest.runAll(runner);
        PersistenceTest.runAll(runner);
        NetworkIntegrationTest.runAll(runner);
        UiSmokeTest.runAll(runner);
        System.exit(runner.printSummaryAndGetExitCode());
    }
}
