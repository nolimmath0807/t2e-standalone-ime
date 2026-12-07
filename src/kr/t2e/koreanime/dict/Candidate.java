// 추천단어 후보 1개를 표현하는 불변 값 객체
package kr.t2e.koreanime.dict;

import java.util.Objects;

/**
 * 추천단어 후보 1개를 나타내는 불변 값 객체.
 */
public final class Candidate {

    /**
     * 추천단어 후보의 출처 유형.
     */
    public enum Type {
        SHORTCUT,
        USER,
        BUILTIN
    }

    private final String display;
    private final String commitText;
    private final Type type;
    private final int score;

    /**
     * 표시 문자열과 확정 문자열을 별도로 지정해 후보를 생성한다.
     */
    public Candidate(String display, String commitText, Type type, int score) {
        this.display = display != null ? display : "";
        this.commitText = commitText != null ? commitText : "";
        this.type = type != null ? type : Type.BUILTIN;
        this.score = score;
    }

    /**
     * 표시 문자열과 확정 문자열이 동일한 후보를 생성한다.
     */
    public Candidate(String text, Type type, int score) {
        this(text, text, type, score);
    }

    /**
     * 후보 바에 표시할 문자열을 반환한다.
     */
    public String display() {
        return display;
    }

    /**
     * 선택 시 입력창에 확정할 문자열을 반환한다.
     */
    public String commitText() {
        return commitText;
    }

    /**
     * 후보의 출처 유형을 반환한다.
     */
    public Type type() {
        return type;
    }

    /**
     * 후보의 우선순위 점수를 반환한다.
     */
    public int score() {
        return score;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Candidate)) {
            return false;
        }
        Candidate other = (Candidate) o;
        return score == other.score
                && type == other.type
                && Objects.equals(display, other.display)
                && Objects.equals(commitText, other.commitText);
    }

    @Override
    public int hashCode() {
        return Objects.hash(display, commitText, type, score);
    }

    @Override
    public String toString() {
        return "Candidate{display='" + display
                + "', commitText='" + commitText
                + "', type=" + type
                + ", score=" + score
                + "}";
    }
}
