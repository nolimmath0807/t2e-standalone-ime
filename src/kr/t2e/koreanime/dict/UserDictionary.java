// 사용자 입력 단어의 빈도를 학습하고 TSV로 영속 저장·조회하는 사용자 사전
package kr.t2e.koreanime.dict;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import kr.t2e.koreanime.hangul.HangulTables;

/** 사용자가 입력·확정한 단어의 빈도를 학습하고 TSV로 저장·복원하는 스레드 안전 사전. */
public class UserDictionary {

    public static final int MAX_ENTRIES = 2000;

    private static final int MIN_WORD_LENGTH = 2;
    private static final int MAX_WORD_LENGTH = 32;
    private static final int MAX_FREQUENCY = 100000;

    private static final Comparator<Entry> ENTRY_ORDER = (a, b) -> {
        int cmp = Integer.compare(b.freq, a.freq);
        if (cmp == 0) {
            cmp = Integer.compare(a.word.length(), b.word.length());
        }
        return cmp != 0 ? cmp : a.word.compareTo(b.word);
    };

    private static final class Entry {
        final String word;
        final String jamo;
        final String lowerWord;
        int freq;
        long lastUpdatedSeq;

        Entry(String word, int freq, long seq) {
            this.word = word;
            this.jamo = HangulTables.decomposeJamo(word);
            this.lowerWord = word.toLowerCase(Locale.ROOT);
            this.freq = freq;
            this.lastUpdatedSeq = seq;
        }
    }

    private final int maxEntries;
    private final Map<String, Entry> entries = new LinkedHashMap<>();
    private long sequence;

    /** 기본 최대 항목 수({@link #MAX_ENTRIES})로 사용자 사전을 생성한다. */
    public UserDictionary() {
        this(MAX_ENTRIES);
    }

    /** 지정한 최대 항목 수로 사용자 사전을 생성한다. */
    public UserDictionary(int maxEntries) {
        if (maxEntries <= 0) {
            throw new IllegalArgumentException("maxEntries must be positive: " + maxEntries);
        }
        this.maxEntries = maxEntries;
    }

    /** 단어를 사전에 기록해 빈도를 1 증가시킨다. */
    public synchronized boolean recordWord(String word) {
        String normalized = normalizeWord(word);
        if (normalized == null) {
            return false;
        }
        Entry existing = entries.get(normalized);
        if (existing != null) {
            existing.freq = Math.min(MAX_FREQUENCY, existing.freq + 1);
            existing.lastUpdatedSeq = ++sequence;
            return true;
        }
        while (entries.size() >= maxEntries) {
            evictLowestFrequency();
        }
        entries.put(normalized, new Entry(normalized, 1, ++sequence));
        return true;
    }

    /** 접두사에 일치하는 사용자 학습 단어 후보를 빈도 우선으로 최대 limit개 반환한다. */
    public synchronized List<Candidate> suggest(String prefix, boolean koMode, int limit) {
        if (prefix == null || prefix.isEmpty() || limit <= 0 || entries.isEmpty()) {
            return Collections.emptyList();
        }
        String key = koMode ? HangulTables.decomposeJamo(prefix) : prefix.toLowerCase(Locale.ROOT);
        if (key.isEmpty()) {
            return Collections.emptyList();
        }
        List<Entry> matched = new ArrayList<>();
        for (Entry entry : entries.values()) {
            if ((koMode ? entry.jamo : entry.lowerWord).startsWith(key)) {
                matched.add(entry);
            }
        }
        if (matched.isEmpty()) {
            return Collections.emptyList();
        }
        Collections.sort(matched, ENTRY_ORDER);
        int count = Math.min(limit, matched.size());
        List<Candidate> results = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            Entry entry = matched.get(i);
            String text = koMode ? entry.word : applyEnglishCase(entry.word, prefix);
            results.add(new Candidate(text, Candidate.Type.USER, entry.freq));
        }
        return results;
    }

    /** 지정한 단어의 누적 빈도를 반환하며 없으면 0을 반환한다. */
    public synchronized int frequencyOf(String word) {
        String normalized = normalizeWord(word);
        Entry entry = normalized != null ? entries.get(normalized) : null;
        return entry != null ? entry.freq : 0;
    }

    /** 현재 사전에 저장된 단어 수를 반환한다. */
    public synchronized int size() {
        return entries.size();
    }

    /** 사전에 저장된 모든 단어를 삭제한다. */
    public synchronized void clear() {
        entries.clear();
        sequence = 0L;
    }

    /** TSV 형식(word\tfreq) 입력 스트림에서 사용자 사전을 복원한다. */
    public synchronized void loadFromReader(Reader reader) throws IOException {
        if (reader == null) {
            return;
        }
        BufferedReader br = new BufferedReader(reader);
        Map<String, Entry> loaded = new LinkedHashMap<>();
        long localSeq = 0L;
        boolean firstLine = true;
        String line;
        while ((line = br.readLine()) != null) {
            if (firstLine) {
                firstLine = false;
                if (line.startsWith("\uFEFF")) {
                    line = line.substring(1);
                }
            }
            int tab = line.indexOf('\t');
            if (line.isEmpty() || line.charAt(0) == '#' || tab <= 0) {
                continue;
            }
            String normalized = normalizeWord(line.substring(0, tab));
            int freq = parseFrequency(line.substring(tab + 1).trim());
            if (normalized == null || freq <= 0) {
                continue;
            }
            Entry existing = loaded.get(normalized);
            if (existing != null) {
                existing.freq = Math.min(MAX_FREQUENCY, existing.freq + freq);
                existing.lastUpdatedSeq = ++localSeq;
            } else {
                loaded.put(normalized, new Entry(normalized, freq, ++localSeq));
            }
        }
        entries.clear();
        sequence = localSeq;
        List<Entry> list = new ArrayList<>(loaded.values());
        if (list.size() > maxEntries) {
            Collections.sort(list, ENTRY_ORDER);
            list = list.subList(0, maxEntries);
        }
        for (Entry entry : list) {
            entries.put(entry.word, entry);
        }
    }

    /** 현재 사전을 빈도 우선 순서의 TSV 형식(word\tfreq)으로 출력한다. */
    public synchronized void saveToWriter(Writer writer) throws IOException {
        if (writer == null) {
            throw new IllegalArgumentException("writer must not be null");
        }
        List<Entry> sorted = new ArrayList<>(entries.values());
        Collections.sort(sorted, ENTRY_ORDER);
        for (Entry entry : sorted) {
            writer.write(entry.word + "\t" + entry.freq + "\n");
        }
        writer.flush();
    }

    /** UTF-8 TSV 파일에서 사전을 복원하며 파일이 없으면 무시한다. */
    public synchronized void loadFromFile(File file) throws IOException {
        if (file == null || !file.exists() || !file.isFile()) {
            return;
        }
        try (Reader r = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8)) {
            loadFromReader(r);
        }
    }

    /** 부모 디렉터리를 생성한 뒤 임시 파일 교체 방식으로 UTF-8 TSV 파일에 저장한다. */
    public synchronized void saveToFile(File file) throws IOException {
        if (file == null) {
            throw new IllegalArgumentException("file must not be null");
        }
        File target = file.getAbsoluteFile();
        File parent = target.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs() && !parent.isDirectory()) {
            throw new IOException("Failed to create parent directory: " + parent);
        }
        File temp = File.createTempFile("userdict_", ".tmp", parent);
        boolean moved = false;
        try {
            try (Writer w = new OutputStreamWriter(new FileOutputStream(temp), StandardCharsets.UTF_8)) {
                saveToWriter(w);
            }
            try {
                Files.move(temp.toPath(), target.toPath(),
                        StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
            moved = true;
        } finally {
            if (!moved && temp.exists()) {
                temp.delete();
            }
        }
    }

    private void evictLowestFrequency() {
        Entry victim = null;
        for (Entry entry : entries.values()) {
            if (victim == null || entry.freq < victim.freq
                    || (entry.freq == victim.freq && entry.lastUpdatedSeq < victim.lastUpdatedSeq)) {
                victim = entry;
            }
        }
        if (victim != null) {
            entries.remove(victim.word);
        }
    }

    private static String normalizeWord(String word) {
        if (word == null || word.length() < MIN_WORD_LENGTH || word.length() > MAX_WORD_LENGTH) {
            return null;
        }
        boolean englishOnly = true;
        for (int i = 0; i < word.length(); i++) {
            char ch = word.charAt(i);
            if (ch == ' ' || ch == '\t' || ch == '\n' || ch == '\r'
                    || Character.isWhitespace(ch) || Character.isISOControl(ch)) {
                return null;
            }
            if (!((ch >= 'A' && ch <= 'Z') || (ch >= 'a' && ch <= 'z'))) {
                englishOnly = false;
            }
        }
        return englishOnly ? word.toLowerCase(Locale.ROOT) : word;
    }

    private static int parseFrequency(String text) {
        try {
            int value = Integer.parseInt(text);
            return value > 0 ? Math.min(MAX_FREQUENCY, value) : -1;
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    private static String applyEnglishCase(String word, String prefix) {
        if (word.isEmpty() || prefix.isEmpty()) {
            return word;
        }
        if (isAllUpperCase(prefix)) {
            return word.toUpperCase(Locale.ROOT);
        }
        char first = prefix.charAt(0);
        if (first >= 'A' && first <= 'Z') {
            return word.substring(0, 1).toUpperCase(Locale.ROOT) + word.substring(1);
        }
        return word;
    }

    private static boolean isAllUpperCase(String text) {
        int upperCount = 0;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch >= 'a' && ch <= 'z') {
                return false;
            }
            if (ch >= 'A' && ch <= 'Z') {
                upperCount++;
            }
        }
        return upperCount >= 2;
    }
}
