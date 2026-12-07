// 최근 복사한 텍스트 목록을 메모리에서 스레드 안전하게 관리하는 클립보드 히스토리 저장소
package kr.t2e.koreanime.clipboard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 최근 복사한 텍스트를 메모리에서 최신순으로 보관하는 순수 Java 히스토리 저장소.
 */
public class ClipboardHistory {

    public static final int MAX_ITEMS = 20;
    public static final int MAX_TEXT_LENGTH = 2000;

    private final int maxItems;
    private final List<String> entries;

    /**
     * 기본 최대 보관 개수({@link #MAX_ITEMS})로 히스토리 저장소를 생성한다.
     */
    public ClipboardHistory() {
        this(MAX_ITEMS);
    }

    /**
     * 지정한 최대 보관 개수로 히스토리 저장소를 생성한다.
     *
     * @param maxItems 최대 보관 항목 수 (1 이상)
     */
    public ClipboardHistory(int maxItems) {
        if (maxItems <= 0) {
            throw new IllegalArgumentException("maxItems must be positive: " + maxItems);
        }
        this.maxItems = maxItems;
        this.entries = new ArrayList<>();
    }

    /**
     * 텍스트를 히스토리 최상단에 추가하거나 이미 존재하면 최상단으로 승격한다.
     *
     * @param text 추가할 텍스트
     * @return 히스토리 내용이나 순서가 변경되었으면 true, 아니면 false
     */
    public synchronized boolean add(String text) {
        if (text == null) {
            return false;
        }
        String normalized = text.length() > MAX_TEXT_LENGTH
                ? text.substring(0, MAX_TEXT_LENGTH)
                : text;
        if (normalized.trim().isEmpty()) {
            return false;
        }

        int existingIndex = entries.indexOf(normalized);
        if (existingIndex == 0) {
            return false;
        }
        if (existingIndex > 0) {
            entries.remove(existingIndex);
        }

        entries.add(0, normalized);
        while (entries.size() > maxItems) {
            entries.remove(entries.size() - 1);
        }
        return true;
    }

    /**
     * 현재 보관 중인 항목들의 불변 스냅샷 복사본을 반환한다.
     *
     * @return 최신순 항목 목록의 불변 스냅샷
     */
    public synchronized List<String> items() {
        return Collections.unmodifiableList(new ArrayList<>(entries));
    }

    /**
     * 지정한 인덱스의 항목을 제거한다.
     *
     * @param index 제거할 항목의 인덱스
     * @return 유효한 인덱스여서 제거되었으면 true, 아니면 false
     */
    public synchronized boolean removeAt(int index) {
        if (index < 0 || index >= entries.size()) {
            return false;
        }
        entries.remove(index);
        return true;
    }

    /**
     * 지정한 문자열과 일치하는 첫 항목을 제거한다.
     *
     * @param text 제거할 텍스트
     * @return 일치하는 항목이 있어 제거되었으면 true, 아니면 false
     */
    public synchronized boolean remove(String text) {
        if (text == null) {
            return false;
        }
        return entries.remove(text);
    }

    /**
     * 보관 중인 모든 항목을 비운다.
     */
    public synchronized void clear() {
        entries.clear();
    }

    /**
     * 현재 보관 중인 항목 수를 반환한다.
     *
     * @return 항목 수
     */
    public synchronized int size() {
        return entries.size();
    }

    /**
     * 히스토리가 비어 있는지 여부를 반환한다.
     *
     * @return 비어 있으면 true, 아니면 false
     */
    public synchronized boolean isEmpty() {
        return entries.isEmpty();
    }
}
