package com.myapp.autoclick;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Path;
import android.graphics.PixelFormat;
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
    private LinearLayout bar, panel, filePanel, nameBox;
    private TextView grip, rec, play, edit, files, min, close, time, selInfo;
    private WindowManager.LayoutParams shieldLp, barLp;
    private Step cur;
    private String curName;
    private boolean mini;
    private int state, orient, recOrient, lastOrient, round, sel, loops, run;
    private long tail, start, lastUp;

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
        if (bar != null) { hideBar(); showBar(); }
    }

    @Override protected boolean onKeyEvent(KeyEvent e) {
        if (e.getKeyCode() != KeyEvent.KEYCODE_VOLUME_DOWN || (state != PLAY && state != REC)) return false;
        if (e.getAction() == KeyEvent.ACTION_DOWN) stopAll();
        return true;
    }

    // ---------- ตั้งค่าเกี่ยวกับออโต้ (อ่านจากหน้าตั้งค่าในแอป) ----------

    private SharedPreferences cfg() { return getSharedPreferences("cfg", 0); }

    // ปรับเวลารอตามความเร็วที่ตั้ง และสุ่มเหลื่อมตามเปอร์เซ็นต์ที่ตั้ง
    private long scaled(long ms) {
        SharedPreferences c = cfg();
        float spd = Math.max(0.25f, c.getInt("speed", 100) / 100f);
        long v = (long) (ms / spd);
        int j = c.getInt("jitter", 0);
        if (j > 0) v = (long) (v * (1f + (rnd.nextFloat() * 2f - 1f) * j / 100f));
        return Math.max(0, v);
    }

    private void buzz() {
        if (bar != null && cfg().getBoolean("haptic", false))
            bar.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
    }

    // ---------- แถบลอย ----------

    void showBar() {
        if (bar != null) return;
        boolean land = orientation() == Configuration.ORIENTATION_LANDSCAPE;
        shield = new View(this);
        shield.setVisibility(View.GONE);
        shield.setOnTouchListener((v, e) -> { capture(e); return true; });
        shieldLp = params(-1, -1, 0, 0, FULL);
        wm.addView(shield, shieldLp);

        bar = new LinearLayout(this);
        bar.setOrientation(land ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        bar.setGravity(Gravity.CENTER);
        bar.setPadding(dp(4), dp(4), dp(4), dp(4));
        bar.setBackground(grad(new int[]{0xF02A1B5E, 0xF07B45B8}, 26, 2, 0x99FF9AD5));
        grip = label("✥", 20, 0, 0);
        rec = key("●", RED, () -> toggleRec());
        play = key("▶", MINT, () -> togglePlay());
        edit = key("✎", VIOLET, () -> toggleEdit());
        files = key("📂", SKY, () -> toggleFiles());
        min = key("−", 0x44FFFFFF, () -> setMini(true));
        close = key("✕", 0x44FFFFFF, () -> hideBar());
        time = label("", 10, 0, 0);
        for (View v : new View[]{grip, rec, play, edit, files, min, close}) bar.addView(v, dp(44), dp(44));
        bar.addView(time, dp(64), dp(36));
        barLp = params(-2, -2, dp(land ? 200 : 8), dp(land ? 8 : 140), FULL);
        drag(grip, bar, barLp, (x, y) -> {}, () -> { if (mini) setMini(false); });
        wm.addView(bar, barLp);
        setMini(false);
    }

    private void hideBar() {
        if (bar == null) return;
        stopAll(false);
        removeQuiet(shield);
        removeQuiet(bar);
        shield = null;
        bar = null;
    }

    private void setMini(boolean m) {
        mini = m;
        View keep = state == REC ? rec : play;
        for (View v : new View[]{rec, play, edit, files, min, close, time})
            v.setVisibility(!m || v == keep ? View.VISIBLE : View.GONE);
        grip.setText(m ? "＋" : "✥");
    }

    private void stopAll() { stopAll(true); }

    private void stopAll(boolean ask) {
        boolean justRecorded = false;
        boolean wasPlay = state == PLAY;
        if (state == REC && !draft.isEmpty()) {
            tail = SystemClock.uptimeMillis() - lastUp;
            orient = recOrient;
            steps.clear();
            steps.addAll(draft);
            curName = null;
            save();
            toast("บันทึก " + steps.size() + " จุดแล้ว");
            justRecorded = true;
        }
        state = IDLE;
        run++;
        cur = null;
        h.removeCallbacksAndMessages(null);
        for (View v : dots) removeQuiet(v);
        dots.clear();
        removeQuiet(panel);
        panel = null;
        closeFiles();
        closeName();
        if (bar != null) {
            shield.setVisibility(View.GONE);
            touchable(bar, barLp, true);
            rec.setText("●");
            play.setText("▶");
            time.setText("");
            setMini(mini);
            if (wasPlay) buzz();
        }
        if (justRecorded && ask && bar != null) h.postDelayed(() -> askName(), 200);
    }

    private void removeQuiet(View v) {
        if (v == null) return;
        try { wm.removeView(v); } catch (Exception ignored) {}
    }

    // ---------- อัด ----------

    private void toggleRec() {
        if (state == REC) { stopAll(); return; }
        stopAll();
        state = REC;
        draft.clear();
        recOrient = orientation();
        start = lastUp = SystemClock.uptimeMillis();
        touchable(shield, shieldLp, true);
        shield.setVisibility(View.VISIBLE);
        rec.setText("■");
        tick();
    }

    private void capture(MotionEvent e) {
        if (state != REC) return;
        float[] q = {e.getRawX(), e.getRawY()};
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) {
            cur = new Step();
            cur.w = Math.max(0, e.getEventTime() - lastUp);
            cur.p.add(q);
        } else if (cur == null) {
            return;
        } else if (a == MotionEvent.ACTION_MOVE) {
            float[] last = cur.p.get(cur.p.size() - 1);
            if (Math.hypot(q[0] - last[0], q[1] - last[1]) > dp(3)) cur.p.add(q);
        } else if (a == MotionEvent.ACTION_UP) {
            final Step s = cur;
            cur = null;
            s.d = Math.max(10, Math.min(59000, e.getEventTime() - e.getDownTime()));
            lastUp = e.getEventTime();
            draft.add(s);
            // ปล่อยให้การกดทะลุลงไป แล้วส่งซ้ำให้แอปข้างล่าง
            touchable(shield, shieldLp, false);
            h.postDelayed(() -> send(s, () -> touchable(shield, shieldLp, true)), 100);
        } else if (a == MotionEvent.ACTION_CANCEL) {
            cur = null;
        }
    }

    private void send(Step s, Runnable done) {
        Path path = new Path();
        path.moveTo(Math.max(0, s.p.get(0)[0]), Math.max(0, s.p.get(0)[1]));
        for (int i = 1; i < s.p.size(); i++) path.lineTo(Math.max(0, s.p.get(i)[0]), Math.max(0, s.p.get(i)[1]));
        GestureDescription g = new GestureDescription.Builder()
            .addStroke(new GestureDescription.StrokeDescription(path, 0, s.d)).build();
        boolean ok = dispatchGesture(g, new GestureResultCallback() {
            @Override public void onCompleted(GestureDescription d) { if (state != IDLE) done.run(); }
            @Override public void onCancelled(GestureDescription d) { if (state != IDLE) done.run(); }
        }, h);
        if (!ok) h.postDelayed(done, s.d);
    }

    // ---------- ตั้งชื่อทันทีหลังอัดเสร็จ ----------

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
        TextView t = label("🌸 อัดเสร็จแล้ว ตั้งชื่อไฟล์เลย", 16, 0, 0);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        box.addView(t, new LinearLayout.LayoutParams(-1, -2));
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
        row.addView(btn("บันทึก 💾", PINK, () -> {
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

    // ---------- เลือกไฟล์จากแถบลอย ----------

    private void toggleFiles() {
        if (filePanel != null) { closeFiles(); return; }
        if (state == REC || state == PLAY) { toast("หยุดก่อน แล้วค่อยเลือกไฟล์"); return; }
        if (state == EDIT) stopAll(false);
        closeName();
        SharedPreferences lib = getSharedPreferences("lib", 0);
        List<String> names = new ArrayList<>(lib.getAll().keySet());
        Collections.sort(names);
        DisplayMetrics m = getResources().getDisplayMetrics();

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(12), dp(14), dp(14));
        box.setBackground(grad(new int[]{0xF52A1B5E, 0xF57B45B8}, 24, 2, 0xAAFF9AD5));
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = label("📂 ไฟล์ที่อัดไว้", 16, 0, 0);
        title.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        head.addView(title, new LinearLayout.LayoutParams(0, dp(40), 1f));
        head.addView(btn("✕", GLASS, () -> closeFiles()), new LinearLayout.LayoutParams(dp(40), dp(40)));
        box.addView(head, new LinearLayout.LayoutParams(-1, -2));
        TextView now = label(curName == null ? "กำลังใช้: การอัดล่าสุด" : "กำลังใช้: " + curName, 12, 0, 0);
        now.setGravity(Gravity.LEFT);
        now.setAlpha(0.85f);
        box.addView(now, new LinearLayout.LayoutParams(-1, -2));

        if (names.isEmpty()) {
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
                TextView a = label((on ? "✓ " : "🌸 ") + n, 15, 0, 0);
                a.setGravity(Gravity.LEFT);
                a.setTypeface(Typeface.DEFAULT_BOLD);
                a.setSingleLine(true);
                a.setEllipsize(TextUtils.TruncateAt.END);
                TextView b = label(inf, 11, 0, 0);
                b.setGravity(Gravity.LEFT);
                b.setAlpha(0.8f);
                b.setSingleLine(true);
                b.setEllipsize(TextUtils.TruncateAt.END);
                txt.addView(a, new LinearLayout.LayoutParams(-1, -2));
                txt.addView(b, new LinearLayout.LayoutParams(-1, -2));
                row.addView(txt, new LinearLayout.LayoutParams(0, -2, 1f));
                row.addView(btn("▶", MINT, () -> pick(n, true)), new LinearLayout.LayoutParams(dp(44), dp(44)));
                row.setOnClickListener(v -> pick(n, false));
                LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
                rp.topMargin = dp(6);
                list.addView(row, rp);
            }
            sv.addView(list);
            int maxList = Math.max(dp(80), Math.min(dp(260), m.heightPixels - dp(190)));
            LinearLayout.LayoutParams svp = new LinearLayout.LayoutParams(-1, Math.min(names.size() * dp(66), maxList));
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
        else toast("เลือก \"" + n + "\" แล้ว กด ▶ เพื่อเล่น");
    }

    // ---------- เล่น ----------

    private boolean ready() {
        if (steps.isEmpty()) { toast("ยังไม่มีการอัด กด ● ก่อน"); return false; }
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
        state = PLAY;
        play.setText("■");
        setMini(mini);
        round = 1;
        // จำนวนรอบที่ตั้งจากหน้าหลักของแอป (ถ้าไม่เคยตั้ง ใช้ค่าที่เก็บมากับไฟล์)
        loops = prefs().getInt("loops", loops);
        start = SystemClock.uptimeMillis();
        tick();
        buzz();
        long delay = cfg().getInt("delay", 0) * 1000L;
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
            if (loops > 0 && round >= loops) {
                toast("เล่นครบ " + loops + " รอบแล้ว");
                stopAll();
                return;
            }
            long gap = Math.max(100, scaled(tail)) + cfg().getInt("rest", 0) * 1000L;
            h.postDelayed(() -> { round++; start = SystemClock.uptimeMillis(); next(0); }, gap);
            return;
        }
        Step s = steps.get(i);
        h.postDelayed(() -> {
            int[] at = new int[2];
            bar.getLocationOnScreen(at);
            float[] q = s.p.get(0);
            boolean over = q[0] >= at[0] && q[0] <= at[0] + bar.getWidth() && q[1] >= at[1] && q[1] <= at[1] + bar.getHeight();
            if (over) touchable(bar, barLp, false);
            h.postDelayed(() -> send(s, () -> {
                if (id != run || state != PLAY) return;
                if (over) touchable(bar, barLp, true);
                next(i + 1);
            }), over ? 100 : 0);
        }, Math.max(50, scaled(s.w)));
    }

    private void tick() {
        long t = (SystemClock.uptimeMillis() - start) / 100;
        time.setText((state == PLAY ? "รอบ " + round + (loops > 0 ? "/" + loops : "") + "\n" : "") + t / 10.0 + " วิ");
        h.postDelayed(() -> tick(), 100);
    }

    // ---------- แก้จุด ----------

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
        panel.addView(key("−", VIOLET, () -> adjust(-1)), dp(46), dp(46));
        panel.addView(key("+", VIOLET, () -> adjust(1)), dp(46), dp(46));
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
        toast("เข้าแอปที่ต้องการ แล้วกด ✎ เพื่อวางจุด");
    }

    // ---------- เก็บ/โหลดข้อมูล ----------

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
        prefs().edit().putString("data", encode()).putString("info", steps.isEmpty() ? null : info()).apply();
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
        try { decode(prefs().getString("data", "")); } catch (Exception e) { steps.clear(); }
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
        stopAll(false);
        try { decode(v.substring(v.indexOf('\n') + 1)); } catch (Exception e) { steps.clear(); return false; }
        curName = name;
        save();
        return true;
    }

    // ---------- ตัวช่วยสร้างหน้าต่าง/ปุ่ม ----------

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

    // ทำงานตั้งแต่นิ้วแตะ เพราะการกดอัตโนมัติอาจตัดการแตะก่อนยกนิ้ว
    private TextView key(String s, int color, Runnable r) {
        TextView t = label(s, s.length() > 1 ? 13 : 18, 0, 0);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setBackground(shape(color, 24, 2, 0x88FFFFFF));
        t.setOnTouchListener((v, e) -> {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) r.run();
            return true;
        });
        return t;
    }

    // ปุ่มทั่วไป (กดแบบปกติ ใช้ในกล่องตั้งชื่อ/รายการไฟล์ ที่ต้องเลื่อนได้)
    private TextView btn(String s, int color, Runnable r) {
        TextView t = label(s, 14, 0, 0);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setBackground(shape(color, 14, 0, 0));
        t.setPadding(dp(12), dp(10), dp(12), dp(10));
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
}
