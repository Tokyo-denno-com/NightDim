package dev.nightdim;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/** リモコンで操作する設定画面。↑↓で行を選び、←→で値を変える。 */
public class MainActivity extends Activity {
    private static final int ACCENT = Color.rgb(255, 176, 64);
    private static final String[] MODES = {Prefs.MODE_AUTO, Prefs.MODE_ON, Prefs.MODE_OFF};
    private static final String[] MODE_LABELS = {"時刻で自動", "いつも暗く", "オフ"};
    private static final String[] ROW_LABELS = {"モード", "暗さ", "暗くする", "戻す", "見本の画面"};

    private final TextView[] values = new TextView[ROW_LABELS.length];
    private final LinearLayout[] rows = new LinearLayout[ROW_LABELS.length];
    private TextView status;
    private int sel = 1;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);
        root.setPadding(dp(96), dp(40), dp(96), dp(32));

        TextView title = text("夜の明るさ", 34, Color.WHITE);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        status = text("", 20, Color.rgb(170, 170, 170));
        status.setPadding(0, dp(6), 0, dp(20));
        root.addView(status);

        for (int i = 0; i < ROW_LABELS.length; i++) {
            root.addView(line());
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(20), dp(12), dp(20), dp(12));
            TextView label = text(ROW_LABELS[i], 24, Color.rgb(200, 200, 200));
            row.addView(label, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            values[i] = text("", 28, Color.WHITE);
            row.addView(values[i]);
            rows[i] = row;
            root.addView(row);
        }
        root.addView(line());

        TextView hint = text("↑↓ 選ぶ　　←→ 変える　　戻る 閉じる（設定は残ります）", 18, Color.rgb(130, 130, 130));
        hint.setPadding(0, dp(18), 0, 0);
        root.addView(hint);

        setContentView(root);
        startService(new Intent(this, DimService.class));
        render();
    }

    @Override protected void onResume() {
        super.onResume();
        render();
    }

    @Override public boolean onKeyDown(int code, KeyEvent e) {
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_UP:
                sel = (sel + rows.length - 1) % rows.length; render(); return true;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                sel = (sel + 1) % rows.length; render(); return true;
            case KeyEvent.KEYCODE_DPAD_LEFT:
                change(-1); return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
                change(+1); return true;
        }
        return super.onKeyDown(code, e);
    }

    private void change(int dir) {
        if (sel == 4) {
            if (dir > 0) startActivity(new Intent(this, DemoActivity.class));
            return;
        }
        Prefs p = Prefs.load(this);
        Intent i = new Intent(this, DimService.class);
        switch (sel) {
            case 0: {
                int idx = 0;
                for (int k = 0; k < MODES.length; k++) if (MODES[k].equals(p.mode)) idx = k;
                idx = (idx + dir + MODES.length) % MODES.length;
                i.putExtra("mode", MODES[idx]);
                break;
            }
            case 1:
                i.putExtra("level", Prefs.clampLevel(p.level + dir * 5));
                i.putExtra("preview", true); // 変えた濃さを6秒だけ見せる
                break;
            case 2:
                i.putExtra("start", Prefs.hm(Prefs.wrapMin(p.startMin + dir * 30)));
                break;
            case 3:
                i.putExtra("end", Prefs.hm(Prefs.wrapMin(p.endMin + dir * 30)));
                break;
        }
        startService(i);
        // サービス側の保存を待たずに表示を更新するため、同じ値を先に書いておく
        android.content.SharedPreferences.Editor ed = Prefs.sp(this).edit();
        if (i.hasExtra("mode")) ed.putString("mode", i.getStringExtra("mode"));
        if (i.hasExtra("level")) ed.putInt("level", i.getIntExtra("level", p.level));
        if (i.hasExtra("start")) ed.putInt("start", Prefs.wrapMin(p.startMin + dir * 30));
        if (i.hasExtra("end")) ed.putInt("end", Prefs.wrapMin(p.endMin + dir * 30));
        ed.commit();
        render();
    }

    private void render() {
        Prefs p = Prefs.load(this);
        int modeIdx = 0;
        for (int k = 0; k < MODES.length; k++) if (MODES[k].equals(p.mode)) modeIdx = k;
        values[0].setText(MODE_LABELS[modeIdx]);
        values[1].setText(p.level + "%");
        values[2].setText(Prefs.hm(p.startMin));
        values[3].setText(Prefs.hm(p.endMin));
        values[4].setText("開く");

        boolean timeRows = Prefs.MODE_AUTO.equals(p.mode);
        values[2].setTextColor(timeRows ? Color.WHITE : Color.rgb(90, 90, 90));
        values[3].setTextColor(timeRows ? Color.WHITE : Color.rgb(90, 90, 90));

        status.setText(p.shouldDimNow() ? "今：暗くしています（" + p.level + "%）" : "今：ふつうの明るさ");

        for (int k = 0; k < rows.length; k++) {
            boolean on = k == sel;
            rows[k].setBackgroundColor(on ? Color.rgb(34, 34, 34) : Color.TRANSPARENT);
            values[k].setText((on ? "◀  " : "") + values[k].getText() + (on ? "  ▶" : ""));
            if (on && (k < 2 || k == 4 || timeRows)) values[k].setTextColor(ACCENT);
        }
    }

    private TextView text(String s, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        // 本体の言語が英語でも漢字を日本語の字形（Noto Sans CJK JP）で出す
        t.setTextLocale(Locale.JAPANESE);
        t.setTextColor(color);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        return t;
    }

    private View line() {
        View v = new View(this);
        v.setBackgroundColor(Color.rgb(48, 48, 48));
        v.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1));
        return v;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
