// JUnit 없이 java -ea 기반 단위 테스트에서 사용하는 공용 assertion 유틸리티
package kr.t2e.koreanime;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;

public final class TestAssert {

    private static final AtomicInteger PASS_COUNT = new AtomicInteger(0);

    private TestAssert() {
    }

    /**
     * JVM assertion(-ea) 활성화 여부를 확인한다.
     * 비활성화 상태이면 IllegalStateException을 던진다.
     */
    public static void requireAssertionsEnabled() {
        boolean enabled = false;
        assert (enabled = true);
        if (!enabled) {
            throw new IllegalStateException(
                    "JVM assertion이 비활성화되어 있습니다. java -ea 옵션으로 실행해야 합니다.");
        }
    }

    /**
     * 누적 통과 건수를 0으로 초기화한다.
     */
    public static void resetCount() {
        PASS_COUNT.set(0);
    }

    /**
     * 현재까지 통과한 assertion 건수를 반환한다.
     */
    public static int count() {
        return PASS_COUNT.get();
    }

    /**
     * 조건이 참인지 검증한다.
     */
    public static void assertTrue(String label, boolean cond) {
        if (!cond) {
            throw new AssertionError(formatFailure(label, "true", "false"));
        }
        PASS_COUNT.incrementAndGet();
    }

    /**
     * 조건이 거짓인지 검증한다.
     */
    public static void assertFalse(String label, boolean cond) {
        if (cond) {
            throw new AssertionError(formatFailure(label, "false", "true"));
        }
        PASS_COUNT.incrementAndGet();
    }

    /**
     * 두 객체가 동등한지 검증한다.
     */
    public static void assertEquals(String label, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) {
            String expectedText = formatValue(expected);
            String actualText = formatValue(actual);
            if (expected != null && actual != null
                    && expectedText.equals(actualText)
                    && !expected.getClass().equals(actual.getClass())) {
                expectedText = expectedText + " <" + expected.getClass().getName() + ">";
                actualText = actualText + " <" + actual.getClass().getName() + ">";
            }
            throw new AssertionError(formatFailure(label, expectedText, actualText));
        }
        PASS_COUNT.incrementAndGet();
    }

    /**
     * 두 정수 값이 같은지 검증한다.
     */
    public static void assertEquals(String label, int expected, int actual) {
        if (expected != actual) {
            throw new AssertionError(formatFailure(
                    label, Integer.toString(expected), Integer.toString(actual)));
        }
        PASS_COUNT.incrementAndGet();
    }

    /**
     * 실제 값이 null인지 검증한다.
     */
    public static void assertNull(String label, Object actual) {
        if (actual != null) {
            throw new AssertionError(formatFailure(label, "null", formatValue(actual)));
        }
        PASS_COUNT.incrementAndGet();
    }

    /**
     * 실제 값이 null이 아닌지 검증한다.
     */
    public static void assertNotNull(String label, Object actual) {
        if (actual == null) {
            throw new AssertionError(formatFailure(label, "not null", "null"));
        }
        PASS_COUNT.incrementAndGet();
    }

    /**
     * 테스트 스위트의 통과 건수 요약을 표준 출력으로 기록한다.
     */
    public static void printSummary(String suiteName) {
        String name = (suiteName == null || suiteName.trim().isEmpty())
                ? "UnnamedSuite"
                : suiteName;
        System.out.println("[PASS] " + name + " (" + PASS_COUNT.get() + "건 통과)");
    }

    private static String formatFailure(String label, String expected, String actual) {
        String safeLabel = (label == null || label.trim().isEmpty()) ? "(unlabeled)" : label;
        return "[FAIL] " + safeLabel + " (기대값=" + expected + ", 실제값=" + actual + ")";
    }

    private static String formatValue(Object value) {
        if (value == null) {
            return "null";
        }
        if (value instanceof String) {
            return "\"" + value + "\"";
        }
        if (value instanceof Character) {
            return "'" + value + "'";
        }
        return String.valueOf(value);
    }
}
