// ClipboardHistory의 추가·중복 승격·상한·절단·삭제·불변성을 검증하는 단위 테스트 스위트
package kr.t2e.koreanime;

import java.util.Arrays;
import java.util.List;
import kr.t2e.koreanime.clipboard.ClipboardHistory;

public final class ClipboardHistoryTest {

    private ClipboardHistoryTest() {
    }

    public static void main(String[] args) {
        TestAssert.requireAssertionsEnabled();
        TestAssert.resetCount();

        testAddRejectsBlankAndMaintainsLatestFirst();
        testDuplicatePromotionAndTopNoOp();
        testMaxItemsLimitDefaultAndCustom();
        testMaxTextLengthTruncation();
        testRemoveClearAndItemsImmutability();

        TestAssert.printSummary("ClipboardHistoryTest");
    }

    private static void testAddRejectsBlankAndMaintainsLatestFirst() {
        ClipboardHistory history = new ClipboardHistory();
        TestAssert.assertTrue("초기 상태는 비어 있음", history.isEmpty());
        TestAssert.assertEquals("초기 크기는 0", 0, history.size());
        TestAssert.assertTrue("초기 items 목록은 비어 있음", history.items().isEmpty());

        TestAssert.assertFalse("null 추가 거부", history.add(null));
        TestAssert.assertFalse("빈 문자열 추가 거부", history.add(""));
        TestAssert.assertFalse("공백만 있는 문자열 추가 거부", history.add("   "));
        TestAssert.assertFalse("개행과 탭만 있는 문자열 추가 거부", history.add("\t\r\n "));
        TestAssert.assertTrue("거부 후에도 비어 있음", history.isEmpty());
        TestAssert.assertEquals("거부 후에도 크기는 0", 0, history.size());

        TestAssert.assertTrue("첫 번째 항목 추가 성공", history.add("첫 번째"));
        TestAssert.assertFalse("추가 후 비어 있지 않음", history.isEmpty());
        TestAssert.assertEquals("첫 번째 항목 추가 후 크기 1", 1, history.size());
        TestAssert.assertEquals("첫 번째 항목이 인덱스 0", "첫 번째", history.items().get(0));

        TestAssert.assertTrue("두 번째 항목 추가 성공", history.add("두 번째"));
        TestAssert.assertTrue("앞뒤 공백 포함 유효 텍스트 추가 성공", history.add("  세 번째  "));
        TestAssert.assertEquals("항목 3개 추가 후 크기 3", 3, history.size());
        TestAssert.assertEquals(
                "최신 항목이 인덱스 0에 위치",
                Arrays.asList("  세 번째  ", "두 번째", "첫 번째"),
                history.items());
    }

    private static void testDuplicatePromotionAndTopNoOp() {
        ClipboardHistory history = new ClipboardHistory();
        history.add("A");
        history.add("B");
        history.add("C");

        TestAssert.assertFalse("이미 최상단인 항목 재추가 시 false", history.add("C"));
        TestAssert.assertEquals("최상단 재추가 후 크기 유지", 3, history.size());
        TestAssert.assertEquals(
                "최상단 재추가 후 순서 유지",
                Arrays.asList("C", "B", "A"),
                history.items());

        TestAssert.assertTrue("가장 오래된 항목 재추가 시 승격 성공", history.add("A"));
        TestAssert.assertEquals("중복 승격 시 크기 증가 없음", 3, history.size());
        TestAssert.assertEquals(
                "승격된 항목이 인덱스 0으로 이동",
                Arrays.asList("A", "C", "B"),
                history.items());

        TestAssert.assertTrue("중간 항목 재추가 시 승격 성공", history.add("C"));
        TestAssert.assertEquals("중간 항목 승격 후 크기 유지", 3, history.size());
        TestAssert.assertEquals(
                "중간 항목 승격 후 순서 확인",
                Arrays.asList("C", "A", "B"),
                history.items());

        TestAssert.assertFalse("승격 직후 최상단 동일 항목 재추가 시 false", history.add("C"));
    }

    private static void testMaxItemsLimitDefaultAndCustom() {
        TestAssert.assertEquals("기본 최대 개수 상수는 20", 20, ClipboardHistory.MAX_ITEMS);

        ClipboardHistory defaultHistory = new ClipboardHistory();
        for (int i = 1; i <= 25; i++) {
            TestAssert.assertTrue("기본 히스토리 항목 추가 " + i, defaultHistory.add("item-" + i));
        }
        TestAssert.assertEquals("기본 상한 20 유지", ClipboardHistory.MAX_ITEMS, defaultHistory.size());
        List<String> defaultItems = defaultHistory.items();
        TestAssert.assertEquals("가장 최신 항목은 item-25", "item-25", defaultItems.get(0));
        TestAssert.assertEquals("가장 오래된 잔존 항목은 item-6", "item-6", defaultItems.get(19));
        TestAssert.assertFalse("초과로 밀려난 item-5 제거됨", defaultItems.contains("item-5"));
        TestAssert.assertFalse("초과로 밀려난 item-1 제거됨", defaultItems.contains("item-1"));

        ClipboardHistory customHistory = new ClipboardHistory(3);
        customHistory.add("1");
        customHistory.add("2");
        customHistory.add("3");
        TestAssert.assertEquals("커스텀 상한 3 도달", 3, customHistory.size());

        TestAssert.assertTrue("커스텀 상한 초과 항목 추가", customHistory.add("4"));
        TestAssert.assertEquals("커스텀 상한 3 유지", 3, customHistory.size());
        TestAssert.assertEquals(
                "가장 오래된 항목 1 제거 확인",
                Arrays.asList("4", "3", "2"),
                customHistory.items());

        TestAssert.assertTrue("상한 상태에서 기존 항목 승격 시 항목 유실 없음", customHistory.add("2"));
        TestAssert.assertEquals("승격 후 커스텀 상한 3 유지", 3, customHistory.size());
        TestAssert.assertEquals(
                "상한 상태 중복 승격 순서 확인",
                Arrays.asList("2", "4", "3"),
                customHistory.items());

        assertThrows(
                "maxItems 0 전달 시 IllegalArgumentException",
                IllegalArgumentException.class,
                new Runnable() {
                    @Override
                    public void run() {
                        new ClipboardHistory(0);
                    }
                });
        assertThrows(
                "maxItems 음수 전달 시 IllegalArgumentException",
                IllegalArgumentException.class,
                new Runnable() {
                    @Override
                    public void run() {
                        new ClipboardHistory(-5);
                    }
                });
    }

    private static void testMaxTextLengthTruncation() {
        TestAssert.assertEquals("최대 텍스트 길이 상수는 2000", 2000, ClipboardHistory.MAX_TEXT_LENGTH);

        ClipboardHistory history = new ClipboardHistory();
        String exactLimit = repeatChar('가', ClipboardHistory.MAX_TEXT_LENGTH);
        TestAssert.assertTrue("2000자 텍스트 추가 성공", history.add(exactLimit));
        TestAssert.assertEquals(
                "2000자 텍스트 길이 유지",
                ClipboardHistory.MAX_TEXT_LENGTH,
                history.items().get(0).length());
        TestAssert.assertEquals("2000자 텍스트 내용 유지", exactLimit, history.items().get(0));

        String overLimit = repeatChar('a', 1999) + "Z" + repeatChar('x', 500);
        String expectedTruncated = overLimit.substring(0, ClipboardHistory.MAX_TEXT_LENGTH);
        TestAssert.assertTrue("2500자 텍스트 추가 성공", history.add(overLimit));
        TestAssert.assertEquals(
                "2000자 초과 텍스트 자동 절단 길이 확인",
                ClipboardHistory.MAX_TEXT_LENGTH,
                history.items().get(0).length());
        TestAssert.assertEquals(
                "2000자 초과 텍스트 앞부분 보존 확인",
                expectedTruncated,
                history.items().get(0));

        String samePrefixDifferentTail = expectedTruncated + "다른꼬리";
        TestAssert.assertFalse(
                "절단 후 최상단과 동일한 텍스트 재추가 시 false",
                history.add(samePrefixDifferentTail));

        history.add("다른 항목");
        TestAssert.assertTrue(
                "절단 후 하위 항목과 일치하는 텍스트 재추가 시 승격",
                history.add(samePrefixDifferentTail));
        TestAssert.assertEquals("절단 후 중복 승격 시 크기 유지", 3, history.size());
        TestAssert.assertEquals("승격된 절단 텍스트가 인덱스 0", expectedTruncated, history.items().get(0));

        String spacesThenTextAfterLimit = repeatChar(' ', ClipboardHistory.MAX_TEXT_LENGTH) + "끝";
        TestAssert.assertFalse(
                "절단 구간이 공백뿐인 장문 추가 거부",
                history.add(spacesThenTextAfterLimit));
    }

    private static void testRemoveClearAndItemsImmutability() {
        ClipboardHistory history = new ClipboardHistory();
        history.add("하나");
        history.add("둘");
        history.add("셋");
        history.add("넷");

        TestAssert.assertFalse("음수 인덱스 removeAt 거부", history.removeAt(-1));
        TestAssert.assertFalse("범위 초과 인덱스 removeAt 거부", history.removeAt(4));
        TestAssert.assertTrue("중간 인덱스 removeAt 성공", history.removeAt(1));
        TestAssert.assertEquals("removeAt 후 크기 3", 3, history.size());
        TestAssert.assertEquals(
                "인덱스 1 제거 후 순서 확인",
                Arrays.asList("넷", "둘", "하나"),
                history.items());

        TestAssert.assertFalse("null remove 거부", history.remove(null));
        TestAssert.assertFalse("없는 항목 remove 거부", history.remove("없는값"));
        TestAssert.assertTrue("존재하는 항목 remove 성공", history.remove("둘"));
        TestAssert.assertFalse("이미 제거된 항목 remove 재호출 거부", history.remove("둘"));
        TestAssert.assertEquals("remove 후 크기 2", 2, history.size());
        TestAssert.assertEquals(
                "remove 후 잔존 순서 확인",
                Arrays.asList("넷", "하나"),
                history.items());

        final List<String> snapshot = history.items();
        assertThrows(
                "items 반환 리스트 add 차단",
                UnsupportedOperationException.class,
                new Runnable() {
                    @Override
                    public void run() {
                        snapshot.add("임의추가");
                    }
                });
        assertThrows(
                "items 반환 리스트 remove 차단",
                UnsupportedOperationException.class,
                new Runnable() {
                    @Override
                    public void run() {
                        snapshot.remove(0);
                    }
                });
        assertThrows(
                "items 반환 리스트 set 차단",
                UnsupportedOperationException.class,
                new Runnable() {
                    @Override
                    public void run() {
                        snapshot.set(0, "변조");
                    }
                });
        assertThrows(
                "items 반환 리스트 clear 차단",
                UnsupportedOperationException.class,
                new Runnable() {
                    @Override
                    public void run() {
                        snapshot.clear();
                    }
                });

        history.add("다섯");
        TestAssert.assertEquals(
                "원본 변경 후 기존 items 스냅샷 불변 확인",
                Arrays.asList("넷", "하나"),
                snapshot);
        TestAssert.assertEquals("원본 크기 3 확인", 3, history.size());
        TestAssert.assertFalse("clear 전 isEmpty는 false", history.isEmpty());

        history.clear();
        TestAssert.assertEquals("clear 후 크기 0", 0, history.size());
        TestAssert.assertTrue("clear 후 isEmpty는 true", history.isEmpty());
        TestAssert.assertTrue("clear 후 items 비어 있음", history.items().isEmpty());
        TestAssert.assertFalse("빈 상태에서 removeAt(0) 거부", history.removeAt(0));
        history.clear();
        TestAssert.assertTrue("빈 상태에서 clear 재호출 안전", history.isEmpty());
    }

    private static String repeatChar(char ch, int count) {
        StringBuilder sb = new StringBuilder(count);
        for (int i = 0; i < count; i++) {
            sb.append(ch);
        }
        return sb.toString();
    }

    private static void assertThrows(
            String label, Class<? extends Throwable> expectedType, Runnable action) {
        try {
            action.run();
        } catch (Throwable thrown) {
            TestAssert.assertTrue(
                    label + " 예외 타입 확인",
                    expectedType.isInstance(thrown));
            return;
        }
        TestAssert.assertTrue(label + " 예외 발생 기대", false);
    }
}
