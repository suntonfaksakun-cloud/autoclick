package com.myapp.autoclick;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;

public class ClickService extends AccessibilityService {
    static ClickService me;
    static class Step { long w, d; final List<float[]> p = new ArrayList<>(); }
    interface Move { void by(float x, float y); }
    private static final int IDLE = 0, REC = 1, PLAY = 2, EDIT = 3;
    private static final int INK = 0xFF2A1B5E, PINK = 0xFFFF6FB5, VIOLET = 0xFF9B6CFF, MINT = 0xFF2ED8A3;
    private static final int SKY = 0xFF4FB6FF, YELLOW = 0xFFFFE27A, RED = 0xFFFF4F8B, WHITE = 0xFFFFFFFF, GLASS = 0x33FFFFFF;
    private static final int PASS = WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
    private static final int FULL = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;

    private final Handler h = new Handler(Looper.getMainLooper());
    private final Random rnd = new Random();
    private final List<Step> steps = new ArrayList<>(), draft = new ArrayList<>();
    private final List<View> dots = new ArrayList<>();
    private WindowManager wm;
    private View shield;
    private LinearLayout bar, panel, filePanel, nameBox, macroCfgBox;
    private Ico grip, rec, play, addPt, edit, files, min, close;
    private TextView time, selInfo;
    private WindowManager.LayoutParams shieldLp, barLp;
    private Step cur;
    private String curName;
    private boolean mini;
    private boolean echoing, skipEcho;
    private long echoUntil;
    private float[] echoPt;
    private Step echoStep;
    private int echoGen, echoTry;
    private boolean macroBar;
    private int state, orient, recOrient, lastOrient, round, sel, loops, run;
    private long tail, start, lastUp;
    private final List<String[]> mItems = new ArrayList<>();
    private boolean macroMode;
    private int mIdx, mRound, mLoops;
    private String lastTime = "";

    private final BroadcastReceiver screenOff = new BroadcastReceiver() {
        public void onReceive(Context c, Intent i) { stopAll(false); }
    };

    @Override protected void onServiceConnected() {
        me = this;
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        lastOrient = orientation();
        load();
        registerReceiver(screenOff, new IntentFilter(Intent.ACTION_SCREEN_OFF));
    }

    @Override public boolean onUnbind(Intent i) {
        hideBar();
        if (me != null) unregisterReceiver(screenOff);
        me = null;
        return super.onUnbind(i);
    }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        if (c.orientation == lastOrient) return;
        lastOrient = c.orientation;
        if (state != IDLE) toast("จอหมุน หยุดการทำงานแล้ว");
        stopAll(false);
        if (bar != null) { boolean mb = macroBar; hideBar(); buildBar(mb); }
    }

    @Override protected boolean onKeyEvent(KeyEvent e) {
        if (e.getKeyCode() != KeyEvent.KEYCODE_VOLUME_DOWN || (state != PLAY && state != REC)) return false;
        if (e.getAction() == KeyEvent.ACTION_DOWN) stopAll();
        return true;
    }

    private SharedPreferences cfg() { return getSharedPreferences("cfg", 0); }

    private long scaled(long ms) {
        SharedPreferences c = cfg();
        float spd = Math.max(0.25f, c.getInt("speed", 100) / 100f);
        long v = (long) (ms / spd);
        int j = macroBar ? 0 : c.getInt("jitter", 0);
        if (j > 0) v = (long) (v * (1f + (rnd.nextFloat() * 2f - 1f) * j / 100f));
        return Math.max(0, v);
    }

    private boolean fast() { return macroBar || cfg().getBoolean("fast", true); }

    private void buzz() {
        if (bar != null && cfg().getBoolean("haptic", false))
            bar.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
    }

    void showBar() { buildBar(false); }

    void showMacroBar() { buildBar(true); }

    void switchMacroProfile(String name) {
        if (name == null) return;
        getSharedPreferences("mcur", 0).edit().putString("name", name).apply();
        if (!macroBar) return;
        stopAll(false);
        load();
        if (time != null) {
            lastTime = "";
            time.setText(name);
        }
        toast("สลับโปรไฟล์: " + name);
    }

    private String activeMacroProfileName() {
        SharedPreferences mc = getSharedPreferences("mcur", 0);
        SharedPreferences mp = getSharedPreferences("mprof", 0);
        String n = mc.getString("name", null);
        if (n != null && mp.contains(n)) return n;
        if (!mp.getAll().isEmpty()) {
            n = mp.getAll().keySet().iterator().next();
            mc.edit().putString("name", n).apply();
            return n;
        }
        n = "โปรไฟล์หลัก";
        mp.edit().putString(n, "1,0,0").apply();
        mc.edit().putString("name", n).apply();
        return n;
    }

    private void buildBar(boolean macro) {
        if (bar != null) {
            if (macroBar == macro) return;
            hideBar();
        }
        macroBar = macro;
        if (macro) curName = activeMacroProfileName();
        load();
        boolean land = orientation() == Configuration.ORIENTATION_LANDSCAPE;
        shield = new Shield(this);
        shield.setVisibility(View.GONE);
        shield.setOnTouchListener((v, e) -> { capture(e); return true; });
        shieldLp = params(-1, -1, 0, 0, FULL);
        wm.addView(shield, shieldLp);

        bar = new LinearLayout(this);
        bar.setOrientation(land ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        bar.setGravity(Gravity.CENTER);
        bar.setPadding(dp(4), dp(4), dp(4), dp(4));
        if (macro) bar.setBackground(grad(new int[]{0xF0123F46, 0xF02A9D8F}, 26, 2, 0x995EEAB4));
        else bar.setBackground(grad(new int[]{0xF02A1B5E, 0xF07B45B8}, 26, 2, 0x99FF9AD5));
        grip = new Ico(this, Ico.DRAG, WHITE, 0.55f);
        rec = ikey(Ico.REC, RED, () -> toggleRec());
        play = ikey(macro ? Ico.BOLT : Ico.PLAY, MINT, () -> togglePlay());
        addPt = ikey(Ico.PLUS, YELLOW, () -> addMacroStep());
        edit = ikey(Ico.EDIT, VIOLET, () -> toggleEdit());
        files = ikey(Ico.FOLDER, SKY, () -> {
            if (macroBar) openMacroSwitcher();
            else toggleFiles();
        });
        min = ikey(Ico.MINUS, 0x44FFFFFF, () -> setMini(true));
        close = ikey(Ico.CLOSE, 0x44FFFFFF, () -> hideBar());
        time = label(macro ? curName : "", 10, 0, 0);
        View[] list = macro
            ? new View[]{grip, rec, play, addPt, files, min, close}
            : new View[]{grip, rec, play, edit, files, min, close};
        for (View v : list) bar.addView(v, dp(44), dp(44));
        bar.addView(time, dp(64), dp(36));
        barLp = params(-2, -2, dp(land ? 200 : 8), dp(land ? 8 : 140), FULL);
        drag(grip, bar, barLp, (x, y) -> {}, () -> { if (mini) setMini(false); });
        wm.addView(bar, barLp);
        setMini(false);
    }

    private void hideBar() {
        if (bar == null) return;
        stopAll(false);
        removeQuiet(macroCfgBox);
        macroCfgBox = null;
        removeQuiet(shield);
        removeQuiet(bar);
        shield = null;
        bar = null;
        macroBar = false;
    }

    private void setMini(boolean m) {
        mini = m;
        View keep = state == REC ? rec : play;
        boolean busy = state == PLAY || state == REC;
        View[] all = new View[]{rec, play, addPt, edit, files, min, close, time};
        for (View v : all) {
            if (v == null) continue;
            boolean show = m ? v == keep : (busy ? v == keep || v == time : true);
            v.setVisibility(show ? View.VISIBLE : View.GONE);
        }
        grip.setType(m ? Ico.PLUS : Ico.DRAG);
    }

    private void paintPlay(boolean on) {
        play.setBackground(shape(on ? RED : MINT, 24, 2, 0x88FFFFFF));
    }

    private void stopAll() { stopAll(true); }

    private void stopAll(boolean ask) {
        boolean justRecorded = false;
        boolean wasPlay = state == PLAY;
        boolean wasMacro = macroMode;
        macroMode = false;
        if (state == REC && !draft.isEmpty()) {
            tail = macroBar ? 0 : SystemClock.uptimeMillis() - lastUp;
            orient = recOrient;
            steps.clear();
            steps.addAll(draft);
            if (!macroBar) curName = null;
            save();
            toast("บันทึก " + steps.size() + " จุดแล้ว");
            justRecorded = true;
        }
        state = IDLE;
        run++;
        cur = null;
        echoing = false;
        skipEcho = false;
        echoGen++;
        h.removeCallbacksAndMessages(null);
        for (View v : dots) removeQuiet(v);
        dots.clear();
        removeQuiet(panel);
        panel = null;
        closeFiles();
        closeName();
        removeQuiet(macroCfgBox);
        macroCfgBox = null;
        if (bar != null) {
            shield.setVisibility(View.GONE);
            touchable(bar, barLp, true);
            rec.setType(Ico.REC);
            play.setType(macroBar ? Ico.BOLT : Ico.PLAY);
            paintPlay(false);
            lastTime = "";
            time.setText(macroBar ? activeMacroProfileName() : "");
            setMini(mini);
            if (wasPlay) buzz();
        }
        if (wasMacro) { load(); curName = macroBar ? activeMacroProfileName() : null; }
        if (justRecorded && ask && bar != null && !macroBar) h.postDelayed(() -> askName(), 200);
    }

    private void removeQuiet(View v) {
        if (v == null) return;
        try { wm.removeView(v); } catch (Exception ignored) {}
    }

    private void addMacroStep() {
        if (state == PLAY || state == REC) { toast("หยุดก่อน แล้วค่อยเพิ่มจุด"); return; }
        DisplayMetrics m = getResources().getDisplayMetrics();
        int idx = steps.size();
        float cx = m.widthPixels * 0.5f + ((idx % 3) - 1) * dp(48);
        float cy = m.heightPixels * 0.45f + ((idx / 3) % 3) * dp(48);
        Step s = new Step();
        s.w = 0;
        s.d = 40;
        s.p.add(new float[]{cx, cy});
        steps.add(s);
        orient = orientation();
        save();
        drawMacroMarkers();
        openMacroStepEditor(idx);
    }

    private void drawMacroMarkers() {
        for (View v : dots) removeQuiet(v);
        dots.clear();
        for (int i = 0; i < steps.size(); i++) {
            final int idx = i;
            final Step s = steps.get(i);
            float[] p0 = s.p.get(0);
            String tag = (i + 1) + (s.p.size() > 1 ? "S" : (s.d > 250 ? "L" : "T"));
            TextView dot = label(tag, 13, s.p.size() > 1 ? SKY : (s.d > 250 ? YELLOW : MINT), 100);
            ((GradientDrawable) dot.getBackground()).setStroke(dp(3), WHITE);
            dot.setTextColor(INK);
            WindowManager.LayoutParams lp = params(dp(44), dp(44), (int) p0[0] - dp(22), (int) p0[1] - dp(22), FULL);
            drag(dot, dot, lp, (dx, dy) -> {
                for (float[] q : s.p) { q[0] += dx; q[1] += dy; }
                save();
            }, () -> openMacroStepEditor(idx));
            wm.addView(dot, lp);
            dots.add(dot);
        }
    }

    private void openMacroStepEditor(final int idx) {
        if (idx < 0 || idx >= steps.size()) return;
        removeQuiet(macroCfgBox);
        macroCfgBox = null;
        final Step s = steps.get(idx);
        final int[] mode = {s.p.size() > 1 ? 2 : (s.d > 250 ? 1 : 0)};
        final long[] pre = {Math.max(0, s.w)};
        final long[] dur = {s.d <= 40 ? 600 : s.d};
        final float[] p0 = s.p.get(0);
        final float[] p1 = s.p.size() > 1 ? s.p.get(s.p.size() - 1) : new float[]{p0[0] + dp(160), p0[1]};

        DisplayMetrics m = getResources().getDisplayMetrics();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(14), dp(16), dp(14));
        box.setBackground(grad(new int[]{0xF5123F46, 0xF52A9D8F}, 22, 2, 0xAA5EEAB4));

        box.addView(label("จุดที่ " + (idx + 1) + " (ดีเลย์ก่อนกด -> กด -> ถัดไปทันที)", 14, 0, 0));

        LinearLayout modes = new LinearLayout(this);
        final TextView[] mBtns = new TextView[3];
        String[] mLabs = {"แตะ", "กดค้าง", "ปัด"};
        final TextView durVal = label("", 14, 0, 0);
        final TextView preVal = label("", 15, 0, 0);
        final Runnable refreshUi = () -> {
            for (int i = 0; i < 3; i++) {
                mBtns[i].setBackground(shape(i == mode[0] ? YELLOW : GLASS, 12, 0, 0));
                mBtns[i].setTextColor(i == mode[0] ? INK : WHITE);
            }
            preVal.setText("ก่อนกด: " + pre[0] + " ms");
            durVal.setText(mode[0] == 0 ? "แตะสั้น: 40 ms" : (mode[0] == 1 ? "ค้าง: " + dur[0] + " ms" : "ปัด: " + dur[0] + " ms"));
        };
        for (int i = 0; i < 3; i++) {
            final int k = i;
            TextView b = btn(mLabs[i], GLASS, () -> { mode[0] = k; refreshUi.run(); });
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(0, -2, 1f);
            if (i > 0) bp.leftMargin = dp(6);
            modes.addView(b, bp);
            mBtns[i] = b;
        }
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(-1, -2);
        mp.topMargin = dp(10);
        box.addView(modes, mp);

        LinearLayout preRow = new LinearLayout(this);
        preRow.setGravity(Gravity.CENTER_VERTICAL);
        preRow.addView(btn("-50", GLASS, () -> { pre[0] = Math.max(0, pre[0] - 50); refreshUi.run(); }), new LinearLayout.LayoutParams(dp(58), -2));
        preRow.addView(preVal, new LinearLayout.LayoutParams(0, -2, 1f));
        preRow.addView(btn("+50", GLASS, () -> { pre[0] = Math.min(60000, pre[0] + 50); refreshUi.run(); }), new LinearLayout.LayoutParams(dp(58), -2));
        LinearLayout.LayoutParams prp = new LinearLayout.LayoutParams(-1, -2);
        prp.topMargin = dp(10);
        box.addView(preRow, prp);

        LinearLayout durRow = new LinearLayout(this);
        durRow.setGravity(Gravity.CENTER_VERTICAL);
        durRow.addView(btn("-100", GLASS, () -> { dur[0] = Math.max(100, dur[0] - 100); refreshUi.run(); }), new LinearLayout.LayoutParams(dp(58), -2));
        durRow.addView(durVal, new LinearLayout.LayoutParams(0, -2, 1f));
        durRow.addView(btn("+100", GLASS, () -> { dur[0] = Math.min(10000, dur[0] + 100); refreshUi.run(); }), new LinearLayout.LayoutParams(dp(58), -2));
        LinearLayout.LayoutParams drp = new LinearLayout.LayoutParams(-1, -2);
        drp.topMargin = dp(8);
        box.addView(durRow, drp);

        refreshUi.run();

        LinearLayout foot = new LinearLayout(this);
        foot.addView(btn("ลบจุด", RED, () -> {
            steps.remove(idx);
            save();
            removeQuiet(macroCfgBox);
            macroCfgBox = null;
            drawMacroMarkers();
        }), new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout.LayoutParams fp2 = new LinearLayout.LayoutParams(0, -2, 1.5f);
        fp2.leftMargin = dp(8);
        foot.addView(btn("บันทึก", MINT, () -> {
            s.w = pre[0];
            s.p.clear();
            s.p.add(new float[]{p0[0], p0[1]});
            if (mode[0] == 0) {
                s.d = 40;
            } else if (mode[0] == 1) {
                s.d = Math.max(300, dur[0]);
            } else {
                s.p.add(new float[]{p1[0], p1[1]});
                s.d = Math.max(120, dur[0]);
            }
            save();
            removeQuiet(macroCfgBox);
            macroCfgBox = null;
            drawMacroMarkers();
        }), fp2);
        LinearLayout.LayoutParams ftp = new LinearLayout.LayoutParams(-1, -2);
        ftp.topMargin = dp(12);
        box.addView(foot, ftp);

        WindowManager.LayoutParams lp = params(Math.min(dp(320), m.widthPixels - dp(24)), -2, 0, dp(16),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        wm.addView(box, lp);
        macroCfgBox = box;
    }

    private void openMacroSwitcher() {
        if (filePanel != null) { closeFiles(); return; }
        SharedPreferences mp = getSharedPreferences("mprof", 0);
        List<String> names = new ArrayList<>(mp.getAll().keySet());
        Collections.sort(names);
        String cur = activeMacroProfileName();
        DisplayMetrics m = getResources().getDisplayMetrics();

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(12), dp(14), dp(14));
        box.setBackground(grad(new int[]{0xF5123F46, 0xF52A9D8F}, 24, 2, 0xAA5EEAB4));
        box.addView(label("สลับโปรไฟล์มาโคร", 15, 0, 0));
        for (final String n : names) {
            boolean on = n.equals(cur);
            TextView b = btn((on ? "* " : "") + n, on ? MINT : GLASS, () -> {
                closeFiles();
                switchMacroProfile(n);
                drawMacroMarkers();
            });
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
            bp.topMargin = dp(6);
            box.addView(b, bp);
        }
        WindowManager.LayoutParams lp = params(Math.min(dp(280), m.widthPixels - dp(24)), -2, 0, 0,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        lp.gravity = Gravity.CENTER;
        wm.addView(box, lp);
        filePanel = box;
    }

    private void toggleRec() {
        if (state == REC) { stopAll(); return; }
        stopAll();
        state = REC;
        draft.clear();
        recOrient = orientation();
        start = lastUp = SystemClock.uptimeMillis();
        touchable(shield, shieldLp, true);
        shield.setVisibility(View.VISIBLE);
        rec.setType(Ico.STOP);
        setMini(mini);
        tick();
    }

    private void capture(MotionEvent e) {
        if (state != REC) return;
        float[] q = {e.getRawX(), e.getRawY()};
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) {
            if (echoing && echoPt != null && SystemClock.uptimeMillis() < echoUntil
                && Math.hypot(q[0] - echoPt[0], q[1] - echoPt[1]) < dp(40)) {
                skipEcho = true;
                return;
            }
            skipEcho = false;
            if (shield instanceof Shield) ((Shield) shield).flash(q[0], q[1]);
            cur = new Step();
            cur.w = (macroBar && draft.isEmpty()) ? 0 : Math.max(0, e.getEventTime() - lastUp);
            cur.p.add(q);
        } else if (skipEcho) {
            if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                skipEcho = false;
                if (echoStep != null && echoTry < 2 && state == REC) { echoTry++; echo(echoStep, 70); }
            }
            return;
        } else if (cur == null) {
            return;
        } else if (a == MotionEvent.ACTION_MOVE) {
            float[] last = cur.p.get(cur.p.size() - 1);
            if (Math.hypot(q[0] - last[0], q[1] - last[1]) > dp(3)) cur.p.add(q);
        } else if (a == MotionEvent.ACTION_UP) {
            final Step s = cur;
            cur = null;
            s.d = Math.max(10, Math.min(59000, e.getEventTime() - e.getDownTime()));
            if (macroBar && s.p.size() == 1 && s.d <= 150) s.d = 40;
            lastUp = e.getEventTime();
            draft.add(s);
            echoTry = 0;
            echo(s, macroBar ? 45 : 60);
        } else if (a == MotionEvent.ACTION_CANCEL) {
            cur = null;
        }
    }

    private void echo(final Step s, final int delay) {
        if (shield == null) return;
        final int id = run;
        final int g = ++echoGen;
        final boolean tap = s.p.size() == 1 && s.d <= 150;
        final long dur = tap ? Math.min(s.d, 40) : s.d;
        echoStep = s;
        echoPt = s.p.get(0);
        echoing = true;
        echoUntil = SystemClock.uptimeMillis() + delay + 60;
        touchable(shield, shieldLp, false);
        h.postDelayed(() -> {
            if (id != run || g != echoGen || state != REC) return;
            send(s, dur, () -> reopenShield(g));
        }, delay);
        if (tap) h.postDelayed(() -> reopenShield(g), delay + dur + 40);
    }

    private void reopenShield(int g) {
        if (g != echoGen || state != REC || shield == null) return;
        echoing = false;
        touchable(shield, shieldLp, true);
    }

    private void send(Step s, Runnable done) { send(s, s.d, done); }

    private void send(Step s, long dur, Runnable done) {
        Path path = new Path();
        path.moveTo(Math.max(0, s.p.get(0)[0]), Math.max(0, s.p.get(0)[1]));
        for (int i = 1; i < s.p.size(); i++) path.lineTo(Math.max(0, s.p.get(i)[0]), Math.max(0, s.p.get(i)[1]));
        GestureDescription g = new GestureDescription.Builder()
            .addStroke(new GestureDescription.StrokeDescription(path, 0, dur)).build();
        boolean ok = dispatchGesture(g, new GestureResultCallback() {
            @Override public void onCompleted(GestureDescription d) { if (state != IDLE) done.run(); }
            @Override public void onCancelled(GestureDescription d) { if (state != IDLE) done.run(); }
        }, h);
        if (!ok) h.postDelayed(done, dur);
    }

    private String autoName() {
        return "อัด " + new SimpleDateFormat("d MMM HH:mm", Locale.getDefault()).format(new Date());
    }

    private String unique(String n) {
        SharedPreferences lib = getSharedPreferences("lib", 0);
        String r = n;
        int i = 2;
        while (lib.contains(r)) r = n + " (" + (i++) + ")";
        return r;
    }

    private void saveNamed(String typed, String def) {
        String n = typed.isEmpty() ? def : typed;
        if (n.length() > 40) n = n.substring(0, 40);
        n = unique(n);
        if (saveAs(n)) {
            curName = n;
            toast("บันทึก \"" + n + "\" แล้ว");
        }
    }

    private void askName() {
        if (bar == null || state != IDLE || steps.isEmpty()) return;
        closeFiles();
        closeName();
        final String def = autoName();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(16), dp(18), dp(16));
        box.setBackground(grad(new int[]{0xF52A1B5E, 0xF57B45B8}, 24, 2, 0xAAFF9AD5));
        box.addView(iconTitle(Ico.FLOWER, PINK, "อัดเสร็จแล้ว ตั้งชื่อไฟล์เลย", 16), new LinearLayout.LayoutParams(-1, -2));
        TextView sub = label(info(), 12, 0, 0);
        sub.setAlpha(0.85f);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.topMargin = dp(4);
        box.addView(sub, sp);
        final EditText in = new EditText(this);
        in.setSingleLine(true);
        in.setHint(def);
        in.setHintTextColor(0x88FFFFFF);
        in.setTextColor(WHITE);
        in.setTextSize(16);
        in.setPadding(dp(14), dp(10), dp(14), dp(10));
        in.setBackground(shape(0x33FFFFFF, 14, 0, 0));
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(-1, -2);
        ip.topMargin = dp(12);
        box.addView(in, ip);
        LinearLayout row = new LinearLayout(this);
        LinearLayout.LayoutParams b1 = new LinearLayout.LayoutParams(0, -2, 1f);
        LinearLayout.LayoutParams b2 = new LinearLayout.LayoutParams(0, -2, 1.5f);
        b1.rightMargin = dp(8);
        row.addView(btn("ข้าม", GLASS, () -> closeName()), b1);
        row.addView(btn("บันทึก", PINK, () -> {
            saveNamed(in.getText().toString().trim(), def);
            closeName();
        }), b2);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
        rp.topMargin = dp(14);
        box.addView(row, rp);

        DisplayMetrics m = getResources().getDisplayMetrics();
        WindowManager.LayoutParams lp = params(Math.min(dp(320), m.widthPixels - dp(24)), -2, 0, 0,
            WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        lp.gravity = Gravity.CENTER;
        lp.dimAmount = 0.5f;
        lp.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
            | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN;
        wm.addView(box, lp);
        nameBox = box;
        in.requestFocus();
    }

    private void closeName() {
        removeQuiet(nameBox);
        nameBox = null;
    }

    private void toggleFiles() {
        if (filePanel != null) { closeFiles(); return; }
        if (state == REC || state == PLAY) { toast("หยุดก่อน แล้วค่อยเลือกไฟล์"); return; }
        if (state == EDIT) stopAll(false);
        closeName();
        SharedPreferences lib = getSharedPreferences("lib", 0);
        List<String> names = new ArrayList<>(lib.getAll().keySet());
        Collections.sort(names);
        List<String> macroNames = new ArrayList<>(macros().getAll().keySet());
        Collections.sort(macroNames);
        DisplayMetrics m = getResources().getDisplayMetrics();

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(12), dp(14), dp(14));
        box.setBackground(grad(new int[]{0xF52A1B5E, 0xF57B45B8}, 24, 2, 0xAAFF9AD5));
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(iconTitle(Ico.FOLDER, SKY, "ไฟล์ที่อัดไว้", 16), new LinearLayout.LayoutParams(0, dp(40), 1f));
        head.addView(ibtn(Ico.CLOSE, GLASS, () -> closeFiles()), new LinearLayout.LayoutParams(dp(40), dp(40)));
        box.addView(head, new LinearLayout.LayoutParams(-1, -2));
        TextView now = label(curName == null ? "กำลังใช้: การอัดล่าสุด" : "กำลังใช้: " + curName, 12, 0, 0);
        now.setGravity(Gravity.LEFT);
        now.setAlpha(0.85f);
        box.addView(now, new LinearLayout.LayoutParams(-1, -2));

        if (names.isEmpty() && macroNames.isEmpty()) {
            TextView none = label("ยังไม่มีไฟล์ อัดเสร็จแล้วตั้งชื่อเพื่อเก็บไว้ได้เลย", 13, 0, 0);
            none.setPadding(0, dp(14), 0, dp(6));
            box.addView(none, new LinearLayout.LayoutParams(-1, -2));
        } else {
            ScrollView sv = new ScrollView(this);
            LinearLayout list = new LinearLayout(this);
            list.setOrientation(LinearLayout.VERTICAL);
            for (final String n : names) {
                String raw = lib.getString(n, "");
                int nl = raw.indexOf('\n');
                String inf = nl > 0 ? raw.substring(0, nl) : "";
                boolean on = n.equals(curName);
                LinearLayout row = new LinearLayout(this);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(12), dp(8), dp(8), dp(8));
                row.setBackground(shape(on ? 0x55FFE27A : GLASS, 16, on ? 2 : 0, YELLOW));
                LinearLayout txt = new LinearLayout(this);
                txt.setOrientation(LinearLayout.VERTICAL);
                LinearLayout line = new LinearLayout(this);
                line.setGravity(Gravity.CENTER_VERTICAL);
                LinearLayout.LayoutParams lip = new LinearLayout.LayoutParams(dp(16), dp(16));
                lip.rightMargin = dp(8);
                line.addView(new Ico(this, on ? Ico.CHECK : Ico.FLOWER, on ? YELLOW : PINK, 1f), lip);
                TextView a = label(n, 15, 0, 0);
                a.setGravity(Gravity.LEFT);
                a.setTypeface(Typeface.DEFAULT_BOLD);
                a.setSingleLine(true);
                a.setEllipsize(TextUtils.TruncateAt.END);
                line.addView(a, new LinearLayout.LayoutParams(0, -2, 1f));
                TextView b = label(inf, 11, 0, 0);
                b.setGravity(Gravity.LEFT);
                b.setAlpha(0.8f);
                b.setSingleLine(true);
                b.setEllipsize(TextUtils.TruncateAt.END);
                txt.addView(line, new LinearLayout.LayoutParams(-1, -2));
                txt.addView(b, new LinearLayout.LayoutParams(-1, -2));
                row.addView(txt, new LinearLayout.LayoutParams(0, -2, 1f));
                row.addView(ibtn(Ico.PLAY, MINT, () -> pick(n, true)), new LinearLayout.LayoutParams(dp(44), dp(44)));
                row.setOnClickListener(v -> pick(n, false));
                LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
                rp.topMargin = dp(6);
                list.addView(row, rp);
            }
            for (final String n : macroNames) {
                String[] ls = macros().getString(n, "").split("\n");
                String ml = ls[0].trim();
                String inf = Math.max(0, ls.length - 1) + " ไฟล์ · "
                    + (ml.isEmpty() || ml.equals("0") ? "วนไม่จำกัด" : "วนทั้งชุด " + ml + " รอบ");
                LinearLayout row = new LinearLayout(this);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(12), dp(8), dp(8), dp(8));
                row.setBackground(shape(0x449B6CFF, 16, 2, VIOLET));
                LinearLayout txt = new LinearLayout(this);
                txt.setOrientation(LinearLayout.VERTICAL);
                TextView a = label("ชุด  " + n, 15, 0, 0);
                a.setGravity(Gravity.LEFT);
                a.setTypeface(Typeface.DEFAULT_BOLD);
                a.setSingleLine(true);
                a.setEllipsize(TextUtils.TruncateAt.END);
                TextView b = label(inf, 11, 0, 0);
                b.setGravity(Gravity.LEFT);
                b.setAlpha(0.8f);
                b.setSingleLine(true);
                txt.addView(a, new LinearLayout.LayoutParams(-1, -2));
                txt.addView(b, new LinearLayout.LayoutParams(-1, -2));
                row.addView(txt, new LinearLayout.LayoutParams(0, -2, 1f));
                row.addView(ibtn(Ico.PLAY, MINT, () -> { closeFiles(); playMacro(n); }), new LinearLayout.LayoutParams(dp(44), dp(44)));
                LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
                rp.topMargin = dp(6);
                list.addView(row, rp);
            }
            sv.addView(list);
            int maxList = Math.max(dp(80), Math.min(dp(260), m.heightPixels - dp(190)));
            LinearLayout.LayoutParams svp = new LinearLayout.LayoutParams(-1, Math.min((names.size() + macroNames.size()) * dp(66), maxList));
            svp.topMargin = dp(4);
            box.addView(sv, svp);
        }
        WindowManager.LayoutParams lp = params(Math.min(dp(300), m.widthPixels - dp(24)), -2, 0, 0,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        lp.gravity = Gravity.CENTER;
        wm.addView(box, lp);
        filePanel = box;
    }

    private void closeFiles() {
        removeQuiet(filePanel);
        filePanel = null;
    }

    private void pick(String n, boolean playNow) {
        closeFiles();
        if (!loadFrom(n)) { toast("เปิดไฟล์ไม่ได้"); return; }
        if (playNow) togglePlay();
        else toast("เลือก \"" + n + "\" แล้ว กดปุ่มเล่นได้เลย");
    }

    private boolean ready() {
        if (steps.isEmpty()) { toast("ยังไม่มีการอัด กดปุ่มอัดหรือปุ่ม + ก่อน"); return false; }
        if (orient == 0) {
            DisplayMetrics m = getResources().getDisplayMetrics();
            steps.get(0).p.set(0, new float[]{m.widthPixels / 2f, m.heightPixels / 2f});
            orient = orientation();
            save();
        }
        if (orient != orientation()) { toast("หมุนจอให้ตรงกับตอนอัดก่อน"); return false; }
        return true;
    }

    private void togglePlay() {
        if (state == PLAY || state == REC) { stopAll(); return; }
        stopAll();
        if (!ready()) return;
        beginPlay(prefs().getInt("loops", loops));
    }

    private void beginPlay(int lp) {
        state = PLAY;
        play.setType(Ico.STOP);
        paintPlay(true);
        setMini(mini);
        round = 1;
        loops = lp;
        start = SystemClock.uptimeMillis();
        tick();
        buzz();
        long delay = fast() ? 0 : cfg().getInt("delay", 0) * 1000L;
        if (delay > 0) toast("เริ่มเล่นใน " + (delay / 1000) + " วินาที");
        final int id = run;
        h.postDelayed(() -> {
            if (id != run || state != PLAY) return;
            start = SystemClock.uptimeMillis();
            next(0);
        }, delay);
    }

    private void next(int i) {
        final int id = run;
        if (i >= steps.size()) {
            long gap = (fast() ? 0 : Math.max(100, scaled(tail))) + (macroBar ? 0 : cfg().getInt("rest", 0)) * 1000L;
            if (loops > 0 && round >= loops) {
                if (macroMode && macroNext()) {
                    h.postDelayed(() -> {
                        if (id != run || state != PLAY) return;
                        start = SystemClock.uptimeMillis();
                        next(0);
                    }, gap);
                    return;
                }
                toast(macroMode ? "ชุดไฟล์เล่นครบแล้ว" : "เล่นครบ " + loops + " รอบแล้ว");
                stopAll();
                return;
            }
            h.postDelayed(() -> { round++; start = SystemClock.uptimeMillis(); next(0); }, gap);
            return;
        }
        Step s = steps.get(i);
        long waitMs = macroBar ? scaled(s.w) : (fast() ? (i == 0 ? 0 : scaled(s.w)) : Math.max(50, scaled(s.w)));
        h.postDelayed(() -> {
            if (id != run || state != PLAY) return;
            int[] at = new int[2];
            bar.getLocationOnScreen(at);
            float[] q = s.p.get(0);
            boolean over = q[0] >= at[0] && q[0] <= at[0] + bar.getWidth() && q[1] >= at[1] && q[1] <= at[1] + bar.getHeight();
            if (over) touchable(bar, barLp, false);
            h.postDelayed(() -> send(s, () -> {
                if (id != run || state != PLAY) return;
                if (over) touchable(bar, barLp, true);
                next(i + 1);
            }), over ? (macroBar ? 40 : 100) : 0);
        }, waitMs);
    }

    private void tick() {
        if (bar != null && !mini) {
            long t = (SystemClock.uptimeMillis() - start) / 1000;
            String head = "";
            if (state == PLAY) {
                head = macroMode
                    ? "ข้อ " + (mIdx + 1) + "/" + mItems.size() + "\nรอบ " + round + "/" + loops + "\n"
                    : "รอบ " + round + (loops > 0 ? "/" + loops : "") + "\n";
            }
            String s = head + t + " วิ";
            if (!s.equals(lastTime)) {
                lastTime = s;
                time.setText(s);
            }
        }
        h.postDelayed(() -> tick(), 1000);
    }

    private SharedPreferences macros() { return getSharedPreferences("macro", 0); }

    void playMacro(String name) {
        String raw = macros().getString(name, null);
        if (raw == null) { toast("ไม่พบชุดไฟล์"); return; }
        showBar();
        stopAll(false);
        SharedPreferences lib = getSharedPreferences("lib", 0);
        String[] lines = raw.split("\n");
        mItems.clear();
        try { mLoops = Math.max(0, Integer.parseInt(lines[0].trim())); } catch (Exception e) { mLoops = 1; }
        int missing = 0;
        for (int i = 1; i < lines.length; i++) {
            String[] a = lines[i].split("\t", 2);
            if (a.length < 2) continue;
            if (lib.contains(a[1])) mItems.add(a); else missing++;
        }
        if (missing > 0) toast("ข้ามไฟล์ที่หายไป " + missing + " ไฟล์");
        if (mItems.isEmpty()) { toast("ชุดนี้ไม่มีไฟล์ให้เล่น"); return; }
        mIdx = 0;
        mRound = 0;
        if (!macroLoad()) return;
        macroMode = true;
        beginPlay(loops);
    }

    private boolean macroLoad() {
        String[] it = mItems.get(mIdx);
        String v = getSharedPreferences("lib", 0).getString(it[1], null);
        boolean ok = false;
        if (v != null) {
            try { decode(v.substring(v.indexOf('\n') + 1)); ok = !steps.isEmpty(); } catch (Exception e) { steps.clear(); }
        }
        if (!ok) { toast("เปิดไฟล์ " + it[1] + " ไม่ได้"); load(); curName = null; return false; }
        if (orient == 0) {
            DisplayMetrics m = getResources().getDisplayMetrics();
            steps.get(0).p.set(0, new float[]{m.widthPixels / 2f, m.heightPixels / 2f});
            orient = orientation();
        }
        if (orient != orientation()) { toast("หมุนจอให้ตรงกับไฟล์ " + it[1]); load(); curName = null; return false; }
        int n = 1;
        try { n = Math.max(1, Integer.parseInt(it[0].trim())); } catch (Exception ignored) {}
        loops = n;
        curName = it[1];
        return true;
    }

    private boolean macroNext() {
        mIdx++;
        if (mIdx >= mItems.size()) {
            mRound++;
            if (mLoops > 0 && mRound >= mLoops) return false;
            mIdx = 0;
        }
        if (!macroLoad()) return false;
        round = 1;
        return true;
    }

    private void toggleEdit() {
        if (state != IDLE) { stopAll(); return; }
        if (!ready()) return;
        closeFiles();
        closeName();
        state = EDIT;
        sel = 0;
        draw();
    }

    private void draw() {
        for (View v : dots) removeQuiet(v);
        dots.clear();
        removeQuiet(panel);
        for (int i = 0; i < steps.size(); i++) {
            final int n = i;
            final Step s = steps.get(i);
            TextView dot = label(String.valueOf(i + 1), 18, PINK, 100);
            WindowManager.LayoutParams lp = params(dp(44), dp(44), (int) s.p.get(0)[0] - dp(22), (int) s.p.get(0)[1] - dp(22), FULL);
            drag(dot, dot, lp, (x, y) -> {
                for (float[] q : s.p) { q[0] += x; q[1] += y; }
                save();
                select(n);
            }, () -> select(n));
            wm.addView(dot, lp);
            dots.add(dot);
        }
        panel = new LinearLayout(this);
        panel.setGravity(Gravity.CENTER);
        panel.setPadding(dp(6), dp(4), dp(6), dp(4));
        panel.setBackground(grad(new int[]{0xF02A1B5E, 0xF07B45B8}, 22, 2, 0x99FF9AD5));
        selInfo = label("", 14, 0, 0);
        panel.addView(selInfo, dp(104), dp(52));
        panel.addView(ikey(Ico.MINUS, VIOLET, () -> adjust(-1)), dp(46), dp(46));
        panel.addView(ikey(Ico.PLUS, VIOLET, () -> adjust(1)), dp(46), dp(46));
        panel.addView(key("ลบ", RED, () -> {
            steps.remove(sel);
            save();
            if (steps.isEmpty()) { stopAll(); return; }
            sel = Math.min(sel, steps.size() - 1);
            draw();
        }), dp(52), dp(46));
        panel.addView(key("เสร็จ", MINT, () -> stopAll()), dp(54), dp(46));
        WindowManager.LayoutParams lp = params(-2, -2, 0, dp(12), WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        wm.addView(panel, lp);
        select(sel);
    }

    private void select(int n) {
        sel = n;
        for (int i = 0; i < dots.size(); i++) {
            GradientDrawable g = round(i == n ? YELLOW : PINK, 100);
            g.setStroke(dp(3), WHITE);
            dots.get(i).setBackground(g);
            ((TextView) dots.get(i)).setTextColor(i == n ? INK : WHITE);
        }
        selInfo.setText("จุดที่ " + (n + 1) + "\nรอ " + steps.get(n).w / 100 / 10.0 + " วิ");
    }

    private void adjust(int dir) {
        Step s = steps.get(sel);
        long by = s.w >= 2000 ? 500 : 100;
        s.w = Math.max(100, Math.min(600000, s.w + dir * by));
        save();
        select(sel);
    }

    void single() {
        if (macroBar) hideBar();
        stopAll();
        steps.clear();
        Step s = new Step();
        s.w = 1000;
        s.d = 10;
        s.p.add(new float[]{0, 0});
        steps.add(s);
        orient = 0;
        tail = 0;
        curName = null;
        save();
        showBar();
        toast("เข้าแอปที่ต้องการ แล้วกดปุ่มแก้จุดเพื่อวางจุด");
    }

    private SharedPreferences prefs() { return getSharedPreferences("s", 0); }

    private String encode() {
        StringBuilder b = new StringBuilder(orient + "," + tail + "," + loops);
        for (Step s : steps) {
            b.append('\n').append(s.w).append(',').append(s.d);
            for (float[] q : s.p) b.append(',').append(q[0]).append(',').append(q[1]);
        }
        return b.toString();
    }

    private String info() {
        long total = tail;
        for (Step s : steps) total += s.w + s.d;
        int lp = prefs().getInt("loops", loops);
        return steps.size() + " จุด ยาว " + total / 100 / 10.0 + " วินาที · "
            + (lp == 0 ? "วนไม่จำกัด" : "วน " + lp + " รอบ");
    }

    private void save() {
        if (macroBar) {
            String name = activeMacroProfileName();
            getSharedPreferences("mprof", 0).edit().putString(name, encode()).apply();
            getSharedPreferences("mcur", 0).edit().putString("name", name).apply();
        } else {
            prefs().edit().putString("data", encode()).putString("info", steps.isEmpty() ? null : info()).apply();
        }
    }

    private void decode(String data) {
        steps.clear();
        orient = 0;
        tail = 0;
        loops = 0;
        if (data == null || data.isEmpty()) return;
        String[] lines = data.split("\n");
        String[] head = lines[0].split(",");
        orient = Integer.parseInt(head[0]);
        tail = Long.parseLong(head[1]);
        loops = head.length > 2 ? Integer.parseInt(head[2]) : 0;
        for (int i = 1; i < lines.length; i++) {
            String[] a = lines[i].split(",");
            Step s = new Step();
            s.w = Long.parseLong(a[0]);
            s.d = Long.parseLong(a[1]);
            for (int j = 2; j + 1 < a.length; j += 2) s.p.add(new float[]{Float.parseFloat(a[j]), Float.parseFloat(a[j + 1])});
            steps.add(s);
        }
    }

    private void load() {
        try {
            if (macroBar) {
                String name = activeMacroProfileName();
                decode(getSharedPreferences("mprof", 0).getString(name, "1,0,0"));
            } else {
                decode(prefs().getString("data", ""));
            }
        } catch (Exception e) { steps.clear(); }
    }

    int loops() { return loops; }

    void setLoops(int n) {
        loops = Math.max(0, Math.min(9999, n));
        save();
    }

    boolean saveAs(String name) {
        if (steps.isEmpty()) return false;
        getSharedPreferences("lib", 0).edit().putString(name, info() + "\n" + encode()).apply();
        return true;
    }

    boolean loadFrom(String name) {
        String v = getSharedPreferences("lib", 0).getString(name, null);
        if (v == null) return false;
        if (macroBar) hideBar();
        stopAll(false);
        try { decode(v.substring(v.indexOf('\n') + 1)); } catch (Exception e) { steps.clear(); return false; }
        curName = name;
        save();
        return true;
    }

    private void drag(View handle, View win, WindowManager.LayoutParams lp, Move moved, Runnable tap) {
        handle.setOnTouchListener(new View.OnTouchListener() {
            float rx, ry;
            int ox, oy;
            boolean dragging;
            public boolean onTouch(View v, MotionEvent e) {
                float x = e.getRawX() - rx, y = e.getRawY() - ry;
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) {
                    rx = e.getRawX(); ry = e.getRawY(); ox = lp.x; oy = lp.y; dragging = false;
                } else if (a == MotionEvent.ACTION_MOVE) {
                    if (Math.hypot(x, y) > dp(8)) dragging = true;
                    if (dragging) {
                        int nx = ox + (int) x, ny = oy + (int) y;
                        if (win == bar) {
                            DisplayMetrics m = getResources().getDisplayMetrics();
                            nx = Math.max(0, Math.min(m.widthPixels - Math.max(win.getWidth(), 1), nx));
                            ny = Math.max(0, Math.min(m.heightPixels - Math.max(win.getHeight(), 1), ny));
                        } else {
                            nx = Math.max(0, nx);
                            ny = Math.max(0, ny);
                        }
                        lp.x = nx;
                        lp.y = ny;
                        wm.updateViewLayout(win, lp);
                    }
                } else if (a == MotionEvent.ACTION_UP) {
                    if (dragging) moved.by(lp.x - ox, lp.y - oy); else tap.run();
                }
                return true;
            }
        });
    }

    private void touchable(View v, WindowManager.LayoutParams lp, boolean on) {
        lp.flags = on ? lp.flags & ~PASS : lp.flags | PASS;
        wm.updateViewLayout(v, lp);
    }

    private WindowManager.LayoutParams params(int w, int ht, int x, int y, int flags) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(w, ht,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, flags, PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.LEFT;
        p.x = x;
        p.y = y;
        if (Build.VERSION.SDK_INT >= 28)
            p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        return p;
    }

    private TextView label(String s, int sp, int color, int radius) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(WHITE);
        t.setGravity(Gravity.CENTER);
        if (color != 0) t.setBackground(round(color, radius));
        return t;
    }

    private LinearLayout iconTitle(int type, int color, String s, int sp) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(sp + 4), dp(sp + 4));
        ip.rightMargin = dp(8);
        r.addView(new Ico(this, type, color, 1f), ip);
        TextView t = label(s, sp, 0, 0);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
        r.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        return r;
    }

    private TextView key(String s, int color, Runnable r) {
        TextView t = label(s, 13, 0, 0);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setBackground(shape(color, 24, 2, 0x88FFFFFF));
        t.setOnTouchListener((v, e) -> {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) r.run();
            return true;
        });
        return t;
    }

    private Ico ikey(int type, int color, Runnable r) {
        Ico t = new Ico(this, type, WHITE, 0.5f);
        t.setBackground(shape(color, 24, 2, 0x88FFFFFF));
        t.setOnTouchListener((v, e) -> {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) r.run();
            return true;
        });
        return t;
    }

    private TextView btn(String s, int color, Runnable r) {
        TextView t = label(s, 14, 0, 0);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setBackground(shape(color, 14, 0, 0));
        t.setPadding(dp(12), dp(10), dp(12), dp(10));
        t.setOnClickListener(v -> r.run());
        return t;
    }

    private Ico ibtn(int type, int color, Runnable r) {
        Ico t = new Ico(this, type, WHITE, 0.5f);
        t.setBackground(shape(color, 14, 0, 0));
        t.setOnClickListener(v -> r.run());
        return t;
    }

    private GradientDrawable round(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }

    private GradientDrawable shape(int color, int radius, int stroke, int strokeColor) {
        GradientDrawable g = round(color, radius);
        if (stroke > 0) g.setStroke(dp(stroke), strokeColor);
        return g;
    }

    private GradientDrawable grad(int[] colors, int radius, int stroke, int strokeColor) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, colors);
        g.setCornerRadius(dp(radius));
        if (stroke > 0) g.setStroke(dp(stroke), strokeColor);
        return g;
    }

    private int orientation() { return getResources().getConfiguration().orientation; }
    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
    @Override public void onAccessibilityEvent(AccessibilityEvent e) {}
    @Override public void onInterrupt() {}

    static class Shield extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float x, y;
        private long t0 = -1;

        Shield(Context c) { super(c); }

        void flash(float rawX, float rawY) {
            int[] l = new int[2];
            getLocationOnScreen(l);
            x = rawX - l[0];
            y = rawY - l[1];
            t0 = SystemClock.uptimeMillis();
            invalidate();
        }

        @Override protected void onDraw(Canvas c) {
            if (t0 < 0) return;
            float f = (SystemClock.uptimeMillis() - t0) / 280f;
            if (f >= 1f) { t0 = -1; return; }
            float d = getResources().getDisplayMetrics().density;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3 * d);
            p.setColor(0xFFFF6FB5);
            p.setAlpha((int) (220 * (1f - f)));
            c.drawCircle(x, y, (14 + 26 * f) * d, p);
            postInvalidateOnAnimation();
        }
    }

    static class Ico extends View {
        static final int DRAG = 0, REC = 1, STOP = 2, PLAY = 3, EDIT = 4, FOLDER = 5,
            MINUS = 6, PLUS = 7, CLOSE = 8, FLOWER = 9, CHECK = 10, BOLT = 11;
        private int type;
        private final int color;
        private final float k;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        Ico(Context c, int type, int color, float k) {
            super(c);
            this.type = type;
            this.color = color;
            this.k = k;
        }

        void setType(int t) { type = t; invalidate(); }

        private void stroke(float w) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(w);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
        }

        private void fill() { p.setStyle(Paint.Style.FILL); }

        private void head(Canvas c, float x, float y, float dx, float dy) {
            Path a = new Path();
            a.moveTo(x + dx * 15, y + dy * 15);
            a.lineTo(x - dy * 13, y + dx * 13);
            a.lineTo(x + dy * 13, y - dx * 13);
            a.close();
            c.drawPath(a, p);
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            float s = Math.min(w, h) / 100f * k;
            c.save();
            c.translate(w / 2f - 50 * s, h / 2f - 50 * s);
            c.scale(s, s);
            p.setShader(null);
            p.setColor(color);
            switch (type) {
                case DRAG:
                    stroke(8);
                    c.drawLine(50, 26, 50, 74, p);
                    c.drawLine(26, 50, 74, 50, p);
                    fill();
                    head(c, 50, 24, 0, -1);
                    head(c, 50, 76, 0, 1);
                    head(c, 24, 50, -1, 0);
                    head(c, 76, 50, 1, 0);
                    break;
                case REC:
                    stroke(8); c.drawCircle(50, 50, 38, p);
                    fill(); c.drawCircle(50, 50, 20, p);
                    break;
                case STOP:
                    fill();
                    c.drawRoundRect(new RectF(24, 24, 76, 76), 10, 10, p);
                    break;
                case PLAY: {
                    Path tr = new Path();
                    tr.moveTo(30, 14); tr.lineTo(30, 86); tr.lineTo(88, 50); tr.close();
                    fill();
                    c.drawPath(tr, p);
                    break;
                }
                case EDIT: {
                    stroke(16);
                    p.setStrokeCap(Paint.Cap.BUTT);
                    c.drawLine(44, 56, 74, 26, p);
                    fill();
                    Path tip = new Path();
                    tip.moveTo(18, 82); tip.lineTo(30, 52); tip.lineTo(48, 70); tip.close();
                    c.drawPath(tip, p);
                    break;
                }
                case FOLDER:
                    fill();
                    c.drawRoundRect(new RectF(10, 22, 44, 44), 6, 6, p);
                    c.drawRoundRect(new RectF(10, 32, 90, 80), 9, 9, p);
                    break;
                case MINUS:
                    stroke(11); c.drawLine(22, 50, 78, 50, p);
                    break;
                case PLUS:
                    stroke(11); c.drawLine(22, 50, 78, 50, p); c.drawLine(50, 22, 50, 78, p);
                    break;
                case CLOSE:
                    stroke(11); c.drawLine(24, 24, 76, 76, p); c.drawLine(76, 24, 24, 76, p);
                    break;
                case FLOWER:
                    fill();
                    for (int i = 0; i < 5; i++) {
                        double a = Math.toRadians(-90 + i * 72);
                        c.drawCircle(50 + 24 * (float) Math.cos(a), 50 + 24 * (float) Math.sin(a), 17, p);
                    }
                    p.setColor(0xFFFFE27A);
                    c.drawCircle(50, 50, 11, p);
                    break;
                case CHECK: {
                    stroke(13);
                    Path ck = new Path();
                    ck.moveTo(20, 52); ck.lineTo(42, 74); ck.lineTo(80, 28);
                    c.drawPath(ck, p);
                    break;
                }
                case BOLT: {
                    Path bt = new Path();
                    bt.moveTo(58, 6); bt.lineTo(22, 56); bt.lineTo(46, 56);
                    bt.lineTo(40, 94); bt.lineTo(78, 40); bt.lineTo(54, 40); bt.close();
                    fill();
                    c.drawPath(bt, p);
                    break;
                }
                default:
                    break;
            }
            c.restore();
        }
    }
}
