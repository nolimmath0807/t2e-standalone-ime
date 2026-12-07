// 사용자 등록 단축어와 상용구 확장을 스레드 안전하게 관리하는 사전
package kr.t2e.koreanime.dict;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import kr.t2e.koreanime.hangul.HangulTables;

/**
 * 사용자가 등록한 단축어 트리거와 확장 문구 매핑을 관리하는 사전.
 */
public class ShortcutDictionary {

    public static final int MAX_TRIGGER_LENGTH = 32;
    public static final int MAX_EXPANSION_LENGTH = 500;
    public static final int MAX_DISPLAY_LENGTH = 14;
    public static final int SCORE_EXACT = 10000;
    public static final int SCORE_PREFIX = 5000;

    private static final String ELLIPSIS = "\u2026";
    private static final String UTF8_BOM = "\uFEFF";

    private static final class Entry {
        final String trigger;
        final String expansion;
        final String decomposedTrigger;

        Entry(String trigger, String expansion, String decomposedTrigger) {
            this.trigger = trigger;
            this.expansion = expansion;
            this.decomposedTrigger = decomposedTrigger;
        }
    }

    private final LinkedHashMap<String, Entry> entries = new LinkedHashMap<>();

    /**
     * 단축어 트리거와 확장 문구를 검증한 뒤 저장하거나 갱신한다.
     *
     * @param trigger 단축어 트리거 문자열 (trim 후 1~32자, 탭/개행 불가)
     * @param expansion 확장 문구 문자열 (trim 후 1~500자, 탭/개행 불가)
     * @return 유효해 저장되었으면 true, 아니면 false
     */
    public synchronized boolean put(String trigger, String expansion) {
        return putInto(entries, trigger, expansion);
    }

    /**
     * 지정한 트리거의 단축어 항목을 삭제한다.
     *
     * @param trigger 삭제할 트리거 문자열
     * @return 항목이 존재해 삭제되었으면 true, 아니면 false
     */
    public synchronized boolean remove(String trigger) {
        if (trigger == null) {
            return false;
        }
        String key = trigger.trim();
        if (key.isEmpty()) {
            return false;
        }
        return entries.remove(key) != null;
    }

    /**
     * 지정한 트리거에 매핑된 확장 문구를 반환한다.
     *
     * @param trigger 조회할 트리거 문자열
     * @return 등록된 확장 문구, 없으면 null
     */
    public synchronized String get(String trigger) {
        if (trigger == null) {
            return null;
        }
        String key = trigger.trim();
        if (key.isEmpty()) {
            return null;
        }
        Entry entry = entries.get(key);
        return entry != null ? entry.expansion : null;
    }

    /**
     * 등록된 모든 단축어 매핑의 불변 사본을 삽입 순서대로 반환한다.
     *
     * @return 삽입 순서를 유지하는 불변 단축어 맵
     */
    public synchronized Map<String, String> all() {
        Map<String, String> copy = new LinkedHashMap<>(entries.size());
        for (Entry entry : entries.values()) {
            copy.put(entry.trigger, entry.expansion);
        }
        return Collections.unmodifiableMap(copy);
    }

    /**
     * 입력 접두사에 일치하는 단축어 후보 목록을 우선순위 순으로 반환한다.
     *
     * @param prefix 현재 입력 접두사
     * @param limit 최대 반환 후보 수
     * @return 정확 일치(10000점) 후 접두사·자모 접두사 일치(5000점) 순의 후보 목록
     */
    public synchronized List<Candidate> suggest(String prefix, int limit) {
        if (prefix == null || prefix.isEmpty() || limit <= 0 || entries.isEmpty()) {
            return Collections.emptyList();
        }
        List<Candidate> result = new ArrayList<>();
        Entry exact = entries.get(prefix);
        if (exact != null) {
            result.add(toCandidate(exact.expansion, SCORE_EXACT));
            if (result.size() >= limit) {
                return result;
            }
        }
        String decomposedPrefix = HangulTables.decomposeJamo(prefix);
        for (Entry entry : entries.values()) {
            if (entry == exact) {
                continue;
            }
            boolean startsDirectly = entry.trigger.startsWith(prefix);
            boolean startsByJamo = !decomposedPrefix.isEmpty()
                    && entry.decomposedTrigger.startsWith(decomposedPrefix);
            if (startsDirectly || startsByJamo) {
                result.add(toCandidate(entry.expansion, SCORE_PREFIX));
                if (result.size() >= limit) {
                    break;
                }
            }
        }
        return result;
    }

    /**
     * 등록된 모든 단축어 항목을 비운다.
     */
    public synchronized void clear() {
        entries.clear();
    }

    /**
     * 현재 등록된 단축어 항목 수를 반환한다.
     *
     * @return 단축어 항목 수
     */
    public synchronized int size() {
        return entries.size();
    }

    /**
     * 탭 구분 텍스트 스트림에서 단축어 목록을 읽어 현재 사전을 교체한다.
     *
     * @param reader 단축어 TSV 데이터를 읽을 리더
     * @throws IOException 읽기 오류가 발생한 경우
     */
    public synchronized void loadFromReader(Reader reader) throws IOException {
        Objects.requireNonNull(reader, "reader");
        BufferedReader buffered = (reader instanceof BufferedReader)
                ? (BufferedReader) reader
                : new BufferedReader(reader);
        LinkedHashMap<String, Entry> loaded = new LinkedHashMap<>();
        boolean firstLine = true;
        String line;
        while ((line = buffered.readLine()) != null) {
            if (firstLine) {
                firstLine = false;
                if (line.startsWith(UTF8_BOM)) {
                    line = line.substring(1);
                }
            }
            if (line.trim().isEmpty()) {
                continue;
            }
            int tabIndex = line.indexOf('\t');
            if (tabIndex <= 0) {
                continue;
            }
            String trigger = line.substring(0, tabIndex);
            String expansion = line.substring(tabIndex + 1);
            putInto(loaded, trigger, expansion);
        }
        entries.clear();
        entries.putAll(loaded);
    }

    /**
     * 현재 등록된 단축어 목록을 탭 구분 텍스트 형식으로 출력한다.
     *
     * @param writer 단축어 TSV 데이터를 기록할 라이터
     * @throws IOException 쓰기 오류가 발생한 경우
     */
    public synchronized void saveToWriter(Writer writer) throws IOException {
        Objects.requireNonNull(writer, "writer");
        for (Entry entry : entries.values()) {
            writer.write(entry.trigger);
            writer.write('\t');
            writer.write(entry.expansion);
            writer.write('\n');
        }
        writer.flush();
    }

    /**
     * UTF-8 파일에서 단축어 목록을 불러오며 파일이 없으면 무시한다.
     *
     * @param file 읽어올 단축어 파일
     * @throws IOException 읽기 오류가 발생한 경우
     */
    public synchronized void loadFromFile(File file) throws IOException {
        if (file == null || !file.exists()) {
            return;
        }
        try (Reader reader = new BufferedReader(
                new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            loadFromReader(reader);
        }
    }

    /**
     * 현재 등록된 단축어 목록을 UTF-8 파일에 저장한다.
     *
     * @param file 저장할 대상 파일
     * @throws IOException 디렉터리 생성 또는 쓰기 오류가 발생한 경우
     */
    public synchronized void saveToFile(File file) throws IOException {
        Objects.requireNonNull(file, "file");
        File parent = file.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs() && !parent.isDirectory()) {
            throw new IOException("Failed to create parent directory (" + parent.getPath() + ")");
        }
        try (Writer writer = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8))) {
            saveToWriter(writer);
        }
    }

    private static boolean putInto(Map<String, Entry> target, String trigger, String expansion) {
        if (trigger == null || expansion == null) {
            return false;
        }
        if (containsForbiddenChar(trigger) || containsForbiddenChar(expansion)) {
            return false;
        }
        String normTrigger = trigger.trim();
        String normExpansion = expansion.trim();
        if (normTrigger.isEmpty() || normExpansion.isEmpty()) {
            return false;
        }
        if (normTrigger.length() > MAX_TRIGGER_LENGTH
                || normExpansion.length() > MAX_EXPANSION_LENGTH) {
            return false;
        }
        String decomposed = HangulTables.decomposeJamo(normTrigger);
        target.put(normTrigger, new Entry(normTrigger, normExpansion, decomposed));
        return true;
    }

    private static boolean containsForbiddenChar(String text) {
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch == '\t' || ch == '\n' || ch == '\r') {
                return true;
            }
        }
        return false;
    }

    private static Candidate toCandidate(String expansion, int score) {
        String display = formatDisplay(expansion);
        return new Candidate(display, expansion, Candidate.Type.SHORTCUT, score);
    }

    private static String formatDisplay(String expansion) {
        if (expansion.length() <= MAX_DISPLAY_LENGTH) {
            return expansion;
        }
        return expansion.substring(0, MAX_DISPLAY_LENGTH - 1) + ELLIPSIS;
    }
}
