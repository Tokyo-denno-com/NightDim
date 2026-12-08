package dev.nightdim;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;

import java.util.Locale;

/**
 * 撮影用の明るい見本の画面。
 * OK で3秒かけて暗くする／戻す。←→ で暗さを5%ずつ。開いている間は時刻の設定より優先する。
 */
public class DemoActivity extends Activity {
    private static final int FADE_MS = 3000;
    private static final int[] TILES = {
            Color.rgb(224, 49, 43), Color.rgb(249, 115, 22), Color.rgb(250, 204, 21),
            Color.rgb(22, 163, 74), Color.rgb(37, 99, 235), Color.rgb(124, 58, 237),
    };

    private boolean dark = false;
    private TextView state;
    private TextView hint;
    private final Handler h = new Handler();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        // 撮影中にスクリーンセーバーが出ないように
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.WHITE);

        LinearLayout center = new LinearLayout(this);
        center.setOrientation(LinearLayout.VERTICAL);
        center.setGravity(Gravity.CENTER_HORIZONTAL);

        TextClock clock = new TextClock(this);
        clock.setFormat12Hour("H:mm");
        clock.setFormat24Hour("H:mm");
        clock.setTextColor(Color.rgb(17, 17, 17));
        clock.setTextSize(TypedValue.COMPLEX_UNIT_SP, 120);
        clock.setTypeface(Typeface.DEFAULT_BOLD);
        clock.setTextLocale(Locale.JAPANESE);
        clock.setGravity(Gravity.CENTER);
        center.addView(clock);

        LinearLayout tiles = new LinearLayout(this);
        tiles.setOrientation(LinearLayout.HORIZONTAL);
        tiles.setGravity(Gravity.CENTER_HORIZONTAL);
        tiles.setPadding(0, dp(28), 0, 0);
        for (int c : TILES) {
            View t = new View(this);
            t.setBackgroundColor(c);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(96), dp(96));
            lp.setMargins(dp(10), 0, dp(10), 0);
            tiles.addView(t, lp);
        }
        center.addView(tiles);

        state = text("", 30, Color.rgb(90, 90, 90));
        state.setPadding(0, dp(36), 0, 0);
        center.addView(state);

        root.addView(center, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        hint = text("OK 暗くする／戻す　　←→ 暗さ　　戻る 閉じる", 18, Color.rgb(150, 150, 150));
        FrameLayout.LayoutParams hp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        hp.bottomMargin = dp(36);
        root.addView(hint, hp);

        setContentView(root);
    }

    @Override protected void onResume() {
        super.onResume();
        dark = false;
        send("off", 600);
        render();
        // 操作の案内は最初の5秒だけ出す（撮影に写り込まないように）
        hint.setVisibility(View.VISIBLE);
        h.postDelayed(new Runnable() {
            @Override public void run() { hint.setVisibility(View.INVISIBLE); }
        }, 5000);
    }

    @Override protected void onPause() {
        h.removeCallbacksAndMessages(null);
        send("clear", 600); // 時刻どおりに戻す
        super.onPause();
    }

    @Override public boolean onKeyDown(int code, KeyEvent e) {
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                dark = !dark;
                send(dark ? "on" : "off", FADE_MS);
                render();
                return true;
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_RIGHT: {
                int lv = Prefs.clampLevel(Prefs.load(this).level + (code == KeyEvent.KEYCODE_DPAD_RIGHT ? 5 : -5));
                Prefs.sp(this).edit().putInt("level", lv).commit();
                Intent i = new Intent(this, DimService.class).putExtra("level", lv);
                if (dark) i.putExtra("demo", "on").putExtra("fadeMs", 400);
                startService(i);
                render();
                return true;
            }
        }
        return super.onKeyDown(code, e);
    }

    private void send(String demo, int fadeMs) {
        startService(new Intent(this, DimService.class).putExtra("demo", demo).putExtra("fadeMs", fadeMs));
    }

    private void render() {
        int lv = Prefs.load(this).level;
        state.setText(dark ? "暗さ " + lv + "%" : "ふつうの明るさ");
    }

    private TextView text(String s, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextLocale(Locale.JAPANESE);
        t.setTextColor(color);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
