package dev.nightdim;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Calendar;

/** 設定の読み書きと「今は暗くする時間か」の判定。 */
final class Prefs {
    static final String MODE_AUTO = "auto"; // 時刻で自動
    static final String MODE_ON = "on";     // いつも暗く
    static final String MODE_OFF = "off";   // 使わない

    final String mode;
    final int level;      // 暗さ（%）。黒い膜の濃さ
    final int startMin;   // 暗くし始める時刻（0時からの分）
    final int endMin;     // 元に戻す時刻（0時からの分）

    private Prefs(String mode, int level, int startMin, int endMin) {
        this.mode = mode;
        this.level = level;
        this.startMin = startMin;
        this.endMin = endMin;
    }

    static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("dim", Context.MODE_PRIVATE);
    }

    static Prefs load(Context c) {
        SharedPreferences p = sp(c);
        return new Prefs(
                p.getString("mode", MODE_AUTO),
                clampLevel(p.getInt("level", 30)),
                p.getInt("start", 22 * 60),
                p.getInt("end", 6 * 60));
    }

    static int clampLevel(int v) {
        return Math.max(0, Math.min(85, v));
    }

    static int wrapMin(int v) {
        int d = 24 * 60;
        return ((v % d) + d) % d;
    }

    static int nowMin() {
        Calendar c = Calendar.getInstance();
        return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
    }

    /** start〜end の間か。日付をまたぐ（22:00〜6:00 など）場合も扱う。 */
    static boolean inWindow(int now, int start, int end) {
        if (start == end) return false;
        if (start < end) return now >= start && now < end;
        return now >= start || now < end;
    }

    boolean shouldDimNow() {
        if (MODE_ON.equals(mode)) return true;
        if (MODE_OFF.equals(mode)) return false;
        return inWindow(nowMin(), startMin, endMin);
    }

    static String hm(int min) {
        return String.format("%d:%02d", min / 60, min % 60);
    }
}
