// HangulAutomata의 스냅샷 및 복원을 위한 불변 상태 모델
package kr.t2e.koreanime.hangul;

public final class HangulState {
    final int cho;
    final int jung;
    final int jong;
    final String committed;
    final boolean canShiftLast;
    final char lastKey;
    final boolean lastDidCommit;
    final int prevCho;
    final int prevJung;
    final int prevJong;
    final char lastTapKey;
    final long lastTapTimeMs;
    final boolean lastTapPromoted;

    HangulState(
            int cho,
            int jung,
            int jong,
            String committed,
            boolean canShiftLast,
            char lastKey,
            boolean lastDidCommit,
            int prevCho,
            int prevJung,
            int prevJong,
            char lastTapKey,
            long lastTapTimeMs,
            boolean lastTapPromoted) {
        this.cho = cho;
        this.jung = jung;
        this.jong = jong;
        this.committed = committed == null ? "" : committed;
        this.canShiftLast = canShiftLast;
        this.lastKey = lastKey;
        this.lastDidCommit = lastDidCommit;
        this.prevCho = prevCho;
        this.prevJung = prevJung;
        this.prevJong = prevJong;
        this.lastTapKey = lastTapKey;
        this.lastTapTimeMs = lastTapTimeMs;
        this.lastTapPromoted = lastTapPromoted;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof HangulState)) {
            return false;
        }
        HangulState other = (HangulState) obj;
        return cho == other.cho
                && jung == other.jung
                && jong == other.jong
                && canShiftLast == other.canShiftLast
                && lastKey == other.lastKey
                && lastDidCommit == other.lastDidCommit
                && prevCho == other.prevCho
                && prevJung == other.prevJung
                && prevJong == other.prevJong
                && lastTapKey == other.lastTapKey
                && lastTapTimeMs == other.lastTapTimeMs
                && lastTapPromoted == other.lastTapPromoted
                && committed.equals(other.committed);
    }

    @Override
    public int hashCode() {
        int result = cho;
        result = 31 * result + jung;
        result = 31 * result + jong;
        result = 31 * result + committed.hashCode();
        result = 31 * result + (canShiftLast ? 1 : 0);
        result = 31 * result + lastKey;
        result = 31 * result + (lastDidCommit ? 1 : 0);
        result = 31 * result + prevCho;
        result = 31 * result + prevJung;
        result = 31 * result + prevJong;
        result = 31 * result + lastTapKey;
        result = 31 * result + (int) (lastTapTimeMs ^ (lastTapTimeMs >>> 32));
        result = 31 * result + (lastTapPromoted ? 1 : 0);
        return result;
    }

    @Override
    public String toString() {
        return "HangulState{"
                + "cho=" + cho
                + ", jung=" + jung
                + ", jong=" + jong
                + ", committed='" + committed + '\''
                + ", canShiftLast=" + canShiftLast
                + ", lastKey=" + lastKey
                + ", lastDidCommit=" + lastDidCommit
                + ", prevCho=" + prevCho
                + ", prevJung=" + prevJung
                + ", prevJong=" + prevJong
                + ", lastTapKey=" + lastTapKey
                + ", lastTapTimeMs=" + lastTapTimeMs
                + ", lastTapPromoted=" + lastTapPromoted
                + '}';
    }
}
