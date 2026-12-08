package dev.nightdim;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.IBinder;
import android.util.Log;
import android.view.View;
import android.view.WindowManager;

/**
 * 画面のいちばん上に半透明の黒い膜を重ねて、全体を暗くする常駐サービス。
 * 30秒ごとに時刻を見て、暗くする時間なら膜を出し、そうでなければ消す。
 *
 * adb からの操作例:
 *   am startservice -n dev.nightdim/.DimService --ei level 40
 *   am startservice -n dev.nightdim/.DimService --es mode on|off|auto
 *   am startservice -n dev.nightdim/.DimService --es start 22:00 --es end 6:00
 *   am startservice -n dev.nightdim/.DimService --ez preview true   (6秒だけ試しに暗くする)
 *   am startservice -n dev.nightdim/.DimService --es demo on|off|clear --ei fadeMs 3000   (見本の画面用)
 */
public class DimService extends Service {
    private static final String TAG = "NightDim";
    private static final long TICK_MS = 30_000;
    private static final long PREVIEW_MS = 6_000;

    private WindowManager wm;
    private View overlay;
    private float current = 0f;       // 今の膜の濃さ 0〜1
    private ValueAnimator anim;
    private final Handler h = new Handler();
    private long previewUntil = 0;
    private Boolean demo = null;      // 見本の画面を開いている間だけの上書き（null＝時刻どおり）

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            apply(4000);
            h.postDelayed(this, TICK_MS);
        }
    };

    private final Runnable previewEnd = new Runnable() {
        @Override public void run() { apply(400); }
    };

    @Override public void onCreate() {
        super.onCreate();
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        Notification n = new Notification.Builder(this)
                .setContentTitle("夜の明るさ")
                .setContentText("時間になったら画面を暗くします")
                .setSmallIcon(android.R.drawable.ic_menu_view)
                .build();
        startForeground(1, n);
        scheduleWatchdog(this);
        h.post(tick);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        long fade = intent != null ? readCommand(intent) : -1;
        apply(fade >= 0 ? fade : 400);
        return START_STICKY;
    }

    /** 指示を読んで保存する。fadeMs が指定されていればその長さを返す（なければ -1）。 */
    private long readCommand(Intent i) {
        SharedPreferences.Editor e = Prefs.sp(this).edit();
        if (i.hasExtra("level")) e.putInt("level", Prefs.clampLevel(i.getIntExtra("level", 30)));
        String mode = i.getStringExtra("mode");
        if (Prefs.MODE_AUTO.equals(mode) || Prefs.MODE_ON.equals(mode) || Prefs.MODE_OFF.equals(mode)) {
            e.putString("mode", mode);
        }
        Integer s = parseHm(i.getStringExtra("start"));
        if (s != null) e.putInt("start", s);
        Integer en = parseHm(i.getStringExtra("end"));
        if (en != null) e.putInt("end", en);
        e.commit();
        if (i.getBooleanExtra("preview", false)) {
            previewUntil = System.currentTimeMillis() + PREVIEW_MS;
            h.removeCallbacks(previewEnd);
            h.postDelayed(previewEnd, PREVIEW_MS + 50);
        }
        String d = i.getStringExtra("demo");
        if ("on".equals(d)) demo = Boolean.TRUE;
        else if ("off".equals(d)) demo = Boolean.FALSE;
        else if ("clear".equals(d)) demo = null;
        return i.getIntExtra("fadeMs", -1);
    }

    private static Integer parseHm(String s) {
        if (s == null) return null;
        try {
            String[] p = s.trim().split(":");
            int v = Integer.parseInt(p[0]) * 60 + (p.length > 1 ? Integer.parseInt(p[1]) : 0);
            return Prefs.wrapMin(v);
        } catch (RuntimeException ex) {
            return null;
        }
    }

    /** 今あるべき濃さへ ms ミリ秒かけて変える。 */
    private void apply(long ms) {
        Prefs p = Prefs.load(this);
        boolean preview = System.currentTimeMillis() < previewUntil;
        boolean dim = preview || (demo != null ? demo : p.shouldDimNow());
        float target = dim ? p.level / 100f : 0f;
        animateTo(target, ms);
    }

    private void animateTo(final float target, long ms) {
        if (Math.abs(target - current) < 0.001f) {
            if (target == 0f) removeOverlay();
            return;
        }
        if (target > 0f && !ensureOverlay()) return;
        if (anim != null) anim.cancel();
        anim = ValueAnimator.ofFloat(current, target);
        anim.setDuration(ms);
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator a) {
                setShade((Float) a.getAnimatedValue());
            }
        });
        anim.addListener(new AnimatorListenerAdapter() {
            private boolean canceled;
            @Override public void onAnimationCancel(Animator a) { canceled = true; }
            @Override public void onAnimationEnd(Animator a) {
                if (canceled) return;
                setShade(target);
                if (target == 0f) removeOverlay();
            }
        });
        anim.start();
    }

    private void setShade(float v) {
        current = v;
        if (overlay != null) overlay.setBackgroundColor(Color.argb(Math.round(v * 255), 0, 0, 0));
    }

    private boolean ensureOverlay() {
        if (overlay != null) return true;
        View v = new View(this);
        v.setBackgroundColor(Color.TRANSPARENT);
        int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
        // いちばん上に出る TYPE_SYSTEM_OVERLAY を先に試し、だめなら TYPE_SYSTEM_ALERT
        int[] types = {
                WindowManager.LayoutParams.TYPE_SYSTEM_OVERLAY,
                WindowManager.LayoutParams.TYPE_SYSTEM_ALERT,
        };
        for (int type : types) {
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    type, flags, PixelFormat.TRANSLUCENT);
            lp.setTitle("NightDim");
            try {
                wm.addView(v, lp);
                overlay = v;
                current = 0f;
                Log.i(TAG, "overlay added type=" + type);
                return true;
            } catch (RuntimeException ex) {
                Log.w(TAG, "overlay type=" + type + " failed: " + ex);
            }
        }
        return false;
    }

    private void removeOverlay() {
        if (overlay == null) return;
        try { wm.removeView(overlay); } catch (RuntimeException ignored) { }
        overlay = null;
        current = 0f;
    }

    /** Fire OS に止められても15分以内に起こし直す。 */
    static void scheduleWatchdog(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pi = PendingIntent.getService(c, 0, new Intent(c, DimService.class), 0);
        long every = AlarmManager.INTERVAL_FIFTEEN_MINUTES;
        am.setInexactRepeating(AlarmManager.RTC, System.currentTimeMillis() + every, every, pi);
    }

    @Override public void onDestroy() {
        h.removeCallbacksAndMessages(null);
        if (anim != null) anim.cancel();
        removeOverlay();
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
