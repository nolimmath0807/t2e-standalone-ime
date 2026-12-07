// 플랫폼에 독립적인 한국어 IME 불변 설정 모델과 빌더를 정의한다.
package kr.t2e.koreanime.settings;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** 한국어 IME 동작 옵션을 담는 플랫폼 독립 불변 설정 객체. */
public final class ImeConfig {

    /** 한영 전환에 사용할 물리 키 조합. */
    public enum ToggleKey {
        ALT_SPACE,
        FN_KEY,
        SHIFT_SPACE,
        CTRL_SPACE
    }

    /** 하단 보조 바와 숫자 패드의 치수 프리셋. */
    public enum BarSize {
        COMPACT(34, 28, 13f, 44, 38, 16f, 44, 36, 15f, 40, 17f),
        STANDARD(40, 34, 14f, 52, 46, 18f, 50, 40, 17f, 46, 19f),
        LARGE(44, 38, 15f, 58, 52, 20f, 56, 46, 19f, 52, 21f);

        private final int candidateRowHeightDp, candidateButtonHeightDp;
        private final int numberRowHeightDp, numberButtonHeightDp;
        private final int mainBarHeightDp, quickSymbolHeightDp, numPadButtonHeightDp;
        private final float candidateTextSp, numberTextSp, quickSymbolTextSp, numPadDigitTextSp;

        BarSize(int candidateRowHeightDp, int candidateButtonHeightDp, float candidateTextSp,
                int numberRowHeightDp, int numberButtonHeightDp, float numberTextSp,
                int mainBarHeightDp, int quickSymbolHeightDp, float quickSymbolTextSp,
                int numPadButtonHeightDp, float numPadDigitTextSp) {
            this.candidateRowHeightDp = candidateRowHeightDp;
            this.candidateButtonHeightDp = candidateButtonHeightDp;
            this.candidateTextSp = candidateTextSp;
            this.numberRowHeightDp = numberRowHeightDp;
            this.numberButtonHeightDp = numberButtonHeightDp;
            this.numberTextSp = numberTextSp;
            this.mainBarHeightDp = mainBarHeightDp;
            this.quickSymbolHeightDp = quickSymbolHeightDp;
            this.quickSymbolTextSp = quickSymbolTextSp;
            this.numPadButtonHeightDp = numPadButtonHeightDp;
            this.numPadDigitTextSp = numPadDigitTextSp;
        }

        public int candidateRowHeightDp() { return candidateRowHeightDp; }
        public int candidateButtonHeightDp() { return candidateButtonHeightDp; }
        public float candidateTextSp() { return candidateTextSp; }
        public int numberRowHeightDp() { return numberRowHeightDp; }
        public int numberButtonHeightDp() { return numberButtonHeightDp; }
        public float numberTextSp() { return numberTextSp; }
        public int mainBarHeightDp() { return mainBarHeightDp; }
        public int quickSymbolHeightDp() { return quickSymbolHeightDp; }
        public float quickSymbolTextSp() { return quickSymbolTextSp; }
        public int numPadButtonHeightDp() { return numPadButtonHeightDp; }
        public float numPadDigitTextSp() { return numPadDigitTextSp; }
    }

    public static final String DEFAULT_CUSTOM_SYMBOLS =
            "ㅋ ㅎ ㅠ ㅡ ~ ! ? @ # * ( ) [ ] { } < > / \\ - _ + = : ; ' \" , . ♡ ★ → ←";
    private static final List<String> DEFAULT_SYMBOL_LIST = parseNonEmptySymbols(DEFAULT_CUSTOM_SYMBOLS);
    private static final ImeConfig DEFAULTS = new Builder().build();

    private final ToggleKey toggleKey;
    private final BarSize barSize;
    private final boolean longPressDouble;
    private final boolean doubleTapConsonant;
    private final boolean spaceDoublePeriod;
    private final boolean fnAsCtrl;
    private final boolean symLongPressVoice;
    private final boolean showCandidateBar;
    private final boolean altWerCandidateSelect;
    private final boolean showNumberRow;
    private final boolean showQuickSymbolRow;
    private final boolean autoEnglishOnEmailUrl;
    private final boolean showLangToast;
    private final boolean hapticFeedback;
    private final String customSymbolsRaw;
    private final List<String> customSymbols;
    private final UiTheme.Spec themeSpec;

    private ImeConfig(Builder builder) {
        this.toggleKey = builder.toggleKey != null ? builder.toggleKey : ToggleKey.ALT_SPACE;
        this.barSize = builder.barSize != null ? builder.barSize : BarSize.STANDARD;
        this.longPressDouble = builder.longPressDouble;
        this.doubleTapConsonant = builder.doubleTapConsonant;
        this.spaceDoublePeriod = builder.spaceDoublePeriod;
        this.fnAsCtrl = builder.fnAsCtrl;
        this.symLongPressVoice = builder.symLongPressVoice;
        this.showCandidateBar = builder.showCandidateBar;
        this.altWerCandidateSelect = builder.altWerCandidateSelect;
        this.showNumberRow = builder.showNumberRow;
        this.showQuickSymbolRow = builder.showQuickSymbolRow;
        this.autoEnglishOnEmailUrl = builder.autoEnglishOnEmailUrl;
        this.showLangToast = builder.showLangToast;
        this.hapticFeedback = builder.hapticFeedback;
        this.customSymbolsRaw = builder.customSymbolsRaw != null ? builder.customSymbolsRaw : DEFAULT_CUSTOM_SYMBOLS;
        this.customSymbols = parseSymbols(this.customSymbolsRaw);
        this.themeSpec = builder.themeSpec != null ? builder.themeSpec : UiTheme.Spec.defaults();
    }

    /** 기본값이 적용된 불변 설정 인스턴스를 반환한다. */
    public static ImeConfig defaults() { return DEFAULTS; }

    /** 공백과 줄바꿈 기준으로 기호 문자열을 분리하며 비어 있으면 기본 기호 목록을 반환한다. */
    public static List<String> parseSymbols(String raw) {
        List<String> parsed = parseNonEmptySymbols(raw);
        return parsed.isEmpty() ? DEFAULT_SYMBOL_LIST : parsed;
    }

    private static List<String> parseNonEmptySymbols(String raw) {
        if (raw == null || raw.isEmpty()) {
            return Collections.emptyList();
        }
        String[] parts = raw.split("\\s+");
        List<String> tokens = new ArrayList<>(parts.length);
        for (String part : parts) {
            if (!part.isEmpty()) {
                tokens.add(part);
            }
        }
        return tokens.isEmpty() ? Collections.emptyList() : Collections.unmodifiableList(tokens);
    }

    public ToggleKey toggleKey() { return toggleKey; }
    public BarSize barSize() { return barSize; }
    public boolean longPressDouble() { return longPressDouble; }
    public boolean doubleTapConsonant() { return doubleTapConsonant; }
    public boolean spaceDoublePeriod() { return spaceDoublePeriod; }
    public boolean fnAsCtrl() { return fnAsCtrl; }
    public boolean symLongPressVoice() { return symLongPressVoice; }
    public boolean showCandidateBar() { return showCandidateBar; }
    public boolean altWerCandidateSelect() { return altWerCandidateSelect; }
    public boolean showNumberRow() { return showNumberRow; }
    public boolean showQuickSymbolRow() { return showQuickSymbolRow; }
    public boolean autoEnglishOnEmailUrl() { return autoEnglishOnEmailUrl; }
    public boolean showLangToast() { return showLangToast; }
    public boolean hapticFeedback() { return hapticFeedback; }
    public List<String> customSymbols() { return customSymbols; }
    public String customSymbolsRaw() { return customSymbolsRaw; }
    public UiTheme.Spec themeSpec() { return themeSpec; }

    /** 현재 설정값을 복사한 새 빌더를 생성한다. */
    public Builder toBuilder() { return new Builder(this); }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof ImeConfig)) return false;
        ImeConfig other = (ImeConfig) obj;
        return toggleKey == other.toggleKey
                && barSize == other.barSize
                && longPressDouble == other.longPressDouble
                && doubleTapConsonant == other.doubleTapConsonant
                && spaceDoublePeriod == other.spaceDoublePeriod
                && fnAsCtrl == other.fnAsCtrl
                && symLongPressVoice == other.symLongPressVoice
                && showCandidateBar == other.showCandidateBar
                && altWerCandidateSelect == other.altWerCandidateSelect
                && showNumberRow == other.showNumberRow
                && showQuickSymbolRow == other.showQuickSymbolRow
                && autoEnglishOnEmailUrl == other.autoEnglishOnEmailUrl
                && showLangToast == other.showLangToast
                && hapticFeedback == other.hapticFeedback
                && Objects.equals(customSymbolsRaw, other.customSymbolsRaw)
                && Objects.equals(customSymbols, other.customSymbols)
                && Objects.equals(themeSpec, other.themeSpec);
    }

    @Override
    public int hashCode() {
        return Objects.hash(
                toggleKey, barSize, longPressDouble, doubleTapConsonant, spaceDoublePeriod,
                fnAsCtrl, symLongPressVoice, showCandidateBar, altWerCandidateSelect,
                showNumberRow, showQuickSymbolRow, autoEnglishOnEmailUrl, showLangToast,
                hapticFeedback, customSymbolsRaw, customSymbols, themeSpec);
    }

    @Override
    public String toString() {
        return "ImeConfig{"
                + "toggleKey=" + toggleKey + ", barSize=" + barSize
                + ", longPressDouble=" + longPressDouble + ", doubleTapConsonant=" + doubleTapConsonant
                + ", spaceDoublePeriod=" + spaceDoublePeriod + ", fnAsCtrl=" + fnAsCtrl
                + ", symLongPressVoice=" + symLongPressVoice + ", showCandidateBar=" + showCandidateBar
                + ", altWerCandidateSelect=" + altWerCandidateSelect + ", showNumberRow=" + showNumberRow
                + ", showQuickSymbolRow=" + showQuickSymbolRow
                + ", autoEnglishOnEmailUrl=" + autoEnglishOnEmailUrl
                + ", showLangToast=" + showLangToast + ", hapticFeedback=" + hapticFeedback
                + ", customSymbolsRaw='" + customSymbolsRaw + '\''
                + ", themeSpec=" + themeSpec
                + '}';
    }

    /** {@link ImeConfig} 인스턴스를 단계적으로 구성하는 빌더. */
    public static final class Builder {

        private ToggleKey toggleKey = ToggleKey.ALT_SPACE;
        private BarSize barSize = BarSize.STANDARD;
        private boolean longPressDouble = true;
        private boolean doubleTapConsonant = false;
        private boolean spaceDoublePeriod = false;
        private boolean fnAsCtrl = true;
        private boolean symLongPressVoice = true;
        private boolean showCandidateBar = true;
        private boolean altWerCandidateSelect = false;
        private boolean showNumberRow = true;
        private boolean showQuickSymbolRow = true;
        private boolean autoEnglishOnEmailUrl = true;
        private boolean showLangToast = true;
        private boolean hapticFeedback = true;
        private String customSymbolsRaw = DEFAULT_CUSTOM_SYMBOLS;
        private UiTheme.Spec themeSpec = UiTheme.Spec.defaults();

        public Builder() {
        }

        private Builder(ImeConfig source) {
            this.toggleKey = source.toggleKey;
            this.barSize = source.barSize;
            this.longPressDouble = source.longPressDouble;
            this.doubleTapConsonant = source.doubleTapConsonant;
            this.spaceDoublePeriod = source.spaceDoublePeriod;
            this.fnAsCtrl = source.fnAsCtrl;
            this.symLongPressVoice = source.symLongPressVoice;
            this.showCandidateBar = source.showCandidateBar;
            this.altWerCandidateSelect = source.altWerCandidateSelect;
            this.showNumberRow = source.showNumberRow;
            this.showQuickSymbolRow = source.showQuickSymbolRow;
            this.autoEnglishOnEmailUrl = source.autoEnglishOnEmailUrl;
            this.showLangToast = source.showLangToast;
            this.hapticFeedback = source.hapticFeedback;
            this.customSymbolsRaw = source.customSymbolsRaw;
            this.themeSpec = source.themeSpec;
        }

        public Builder toggleKey(ToggleKey toggleKey) {
            this.toggleKey = toggleKey != null ? toggleKey : ToggleKey.ALT_SPACE;
            return this;
        }

        public Builder barSize(BarSize barSize) {
            this.barSize = barSize != null ? barSize : BarSize.STANDARD;
            return this;
        }

        public Builder longPressDouble(boolean longPressDouble) { this.longPressDouble = longPressDouble; return this; }
        public Builder doubleTapConsonant(boolean doubleTapConsonant) { this.doubleTapConsonant = doubleTapConsonant; return this; }
        public Builder spaceDoublePeriod(boolean spaceDoublePeriod) { this.spaceDoublePeriod = spaceDoublePeriod; return this; }
        public Builder fnAsCtrl(boolean fnAsCtrl) { this.fnAsCtrl = fnAsCtrl; return this; }
        public Builder symLongPressVoice(boolean symLongPressVoice) { this.symLongPressVoice = symLongPressVoice; return this; }
        public Builder showCandidateBar(boolean showCandidateBar) { this.showCandidateBar = showCandidateBar; return this; }
        public Builder altWerCandidateSelect(boolean altWerCandidateSelect) { this.altWerCandidateSelect = altWerCandidateSelect; return this; }
        public Builder showNumberRow(boolean showNumberRow) { this.showNumberRow = showNumberRow; return this; }
        public Builder showQuickSymbolRow(boolean showQuickSymbolRow) { this.showQuickSymbolRow = showQuickSymbolRow; return this; }
        public Builder autoEnglishOnEmailUrl(boolean autoEnglishOnEmailUrl) { this.autoEnglishOnEmailUrl = autoEnglishOnEmailUrl; return this; }
        public Builder showLangToast(boolean showLangToast) { this.showLangToast = showLangToast; return this; }
        public Builder hapticFeedback(boolean hapticFeedback) { this.hapticFeedback = hapticFeedback; return this; }

        public Builder customSymbolsRaw(String customSymbolsRaw) {
            this.customSymbolsRaw = customSymbolsRaw != null ? customSymbolsRaw : DEFAULT_CUSTOM_SYMBOLS;
            return this;
        }

        public Builder themeSpec(UiTheme.Spec themeSpec) {
            this.themeSpec = themeSpec != null ? themeSpec : UiTheme.Spec.defaults();
            return this;
        }

        public ImeConfig build() { return new ImeConfig(this); }
    }
}
