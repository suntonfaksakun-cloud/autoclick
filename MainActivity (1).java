package com.myapp.autoclick;

import android.animation.Animator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;

public class MainActivity extends Activity {
    private static final int CYAN = 0xFF6FE7FF, YELLOW = 0xFFFFE27A, MINT = 0xFF7DFFC8;
    private static final int WHITE = 0xFFFFFFFF, MUTE = 0xFFE9DCFF, INK = 0xFF3B1E6E, SKYC = 0xFF4FB6FF;
    private static final int GLASS = 0x26FFFFFF, EDGE = 0x66FFB3E0;
    private static final String[][] SLIDES = {
        {"อัดการกด", "แตะ ลาก ปัดหน้าจอ แล้วแอปจะจำจังหวะและเวลารอให้ครบ"},
        {"เล่นวนซ้ำ", "ตั้งจำนวนรอบได้ถึง 9999 หรือวนไม่จำกัด กดปุ่มลดเสียงเพื่อหยุดฉุกเฉิน"},
        {"เก็บเป็นไฟล์", "ตั้งชื่อการอัดไว้ใช้ซ้ำ และเลือกไฟล์จากแถบลอยได้โดยไม่ต้องกลับมาที่แอป"}
    };
    private static final int[] SLIDE_ICON = {Icon.REC, Icon.LOOP, Icon.FOLDER};

    private static final int[][] THEMES = {
        {0xFF241554, 0xFF5A33A0, 0xFFC4559E, 0xFFFF6FB5, 0xFF9B6CFF},
        {0xFF0B1F3A, 0xFF16507A, 0xFF2A9DB5, 0xFF4FD1E8, 0xFF3B82F6},
        {0xFF0B2A24, 0xFF14604F, 0xFF2FB38A, 0xFF5EEAB4, 0xFF22A6B3},
        {0xFF3A1208, 0xFF9A3412, 0xFFF59E0B, 0xFFFF8A3D, 0xFFE11D48},
        {0xFF0E0E12, 0xFF1B1B26, 0xFF2A2A3A, 0xFFB69CFF, 0xFF6C5CE7}
    };
    private static final String[] THEME_NAMES = {"ชมพู", "ฟ้า", "เขียว", "ส้ม", "มืด"};

    private int BG0 = 0xFF241554, BG1 = 0xFF5A33A0, BG2 = 0xFFC4559E;
    private int PINK = 0xFFFF6FB5, VIOLET = 0xFF9B6CFF;

    private static boolean splashDone;
    private final List<Animator> anims = new ArrayList<>();
    private LinearLayout col;
    private ScrollView scroll;
    private ScrollView lastSv;
    private boolean inSettings;

    @Override protected void onResume() {
        super.onResume();
        applyTheme();
        if (!splashDone) { splashDone = true; showSplash(); }
        else route();
    }

    @Override protected void onPause() {
        stopAnims();
        super.onPause();
    }

    private void stopAnims() {
        for (Animator a : anims) a.cancel();
        anims.clear();
    }

    private SharedPreferences cfg() { return getSharedPreferences("cfg", 0); }

    private void applyTheme() {
        int t = cfg().getInt("theme", 0);
        if (t < 0 || t >= THEMES.length) t = 0;
        int[] c = THEMES[t];
        BG0 = c[0]; BG1 = c[1]; BG2 = c[2]; PINK = c[3]; VIOLET = c[4];
        getWindow().setStatusBarColor(BG0);
        getWindow().setNavigationBarColor(BG2);
    }

    private void showSettings() {
        final int keepY = (inSettings && lastSv != null) ? lastSv.getScrollY() : 0;
        inSettings = true;
        LinearLayout c = shell();

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = chipBtn("กลับ", 0x33FFFFFF, WHITE, v -> route());
        back.setPadding(dp(18), dp(10), dp(18), dp(10));
        top.addView(back, new LinearLayout.LayoutParams(-2, -2));
        TextView title = text("ตั้งค่า", 24, WHITE, true);
        title.setPadding(dp(14), 0, 0, 0);
        title.setShadowLayer(dp(8), 0, 0, PINK);
        top.addView(title);
        c.addView(top, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout tc = new LinearLayout(this);
        tc.setOrientation(LinearLayout.VERTICAL);
        tc.setPadding(dp(18), dp(16), dp(18), dp(16));
        tc.setBackground(rr(GLASS, 24, EDGE));
        tc.addView(iconText(Icon.STAR, YELLOW, "สีธีมแอป", 15, WHITE, true));
        TextView th = text("แตะเพื่อเปลี่ยนสีทั้งแอป", 12, MUTE, false);
        th.setPadding(0, dp(2), 0, dp(14));
        tc.addView(th);
        LinearLayout row = new LinearLayout(this);
        final int curTheme = cfg().getInt("theme", 0);
        for (int i = 0; i < THEMES.length; i++) {
            final int idx = i;
            LinearLayout sw = new LinearLayout(this);
            sw.setOrientation(LinearLayout.VERTICAL);
            sw.setGravity(Gravity.CENTER_HORIZONTAL);
            View dot = new View(this);
            GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{THEMES[i][1], THEMES[i][3]});
            g.setShape(GradientDrawable.OVAL);
            g.setStroke(dp(i == curTheme ? 4 : 1), i == curTheme ? WHITE : 0x55FFFFFF);
            dot.setBackground(g);
            sw.addView(dot, new LinearLayout.LayoutParams(dp(46), dp(46)));
            TextView nm = text(THEME_NAMES[i], 12, i == curTheme ? WHITE : MUTE, i == curTheme);
            nm.setGravity(Gravity.CENTER);
            nm.setPadding(0, dp(6), 0, 0);
            sw.addView(nm, new LinearLayout.LayoutParams(-2, -2));
            sw.setOnClickListener(v -> {
                cfg().edit().putInt("theme", idx).apply();
                applyTheme();
                showSettings();
            });
            row.addView(sw, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        tc.addView(row);
        LinearLayout.LayoutParams tcp = new LinearLayout.LayoutParams(-1, -2);
        tcp.topMargin = dp(20);
        c.addView(tc, tcp);

        LinearLayout ac = new LinearLayout(this);
        ac.setOrientation(LinearLayout.VERTICAL);
        ac.setPadding(dp(18), dp(16), dp(18), dp(10));
        ac.setBackground(rr(GLASS, 24, EDGE));
        ac.addView(iconText(Icon.PLAY, MINT, "ตั้งค่าการเล่นอัตโนมัติ", 15, WHITE, true));
        ac.addView(toggle("fast", true, "เริ่มทันที (แถบอัดปกติ)",
            "กดเล่นแล้วเริ่มกดตามที่อัดไว้ทันที ข้ามเวลารอก่อนจุดแรก ไม่หน่วงเริ่ม"));
        ac.addView(stepperRow("delay", 0, 0, 10, 1, " วิ", "หน่วงก่อนเริ่มเล่น",
            "ใช้เมื่อปิดโหมดเริ่มทันที ให้เวลาสลับไปแอปที่ต้องการก่อนเริ่มกด"));
        ac.addView(chipsRow("speed", 100, new int[]{50, 75, 100, 150, 200},
            new String[]{"0.5x", "0.75x", "1x", "1.5x", "2x"}, "ความเร็วเล่น",
            "ปรับเวลารอระหว่างจุด (ไม่เปลี่ยนเวลากดค้างหรือปัด)"));
        ac.addView(chipsRow("jitter", 0, new int[]{0, 10, 20, 30},
            new String[]{"ปิด", "±10%", "±20%", "±30%"}, "สุ่มเวลารอ",
            "เหลื่อมเวลารอแต่ละจุดเล็กน้อย ให้ไม่ตายตัว"));
        ac.addView(stepperRow("rest", 0, 0, 30, 1, " วิ", "พักระหว่างรอบ",
            "รอเพิ่มก่อนเริ่มรอบถัดไป"));
        ac.addView(toggle("haptic", false, "สั่นเตือน", "สั่นตอนเริ่มและหยุดเล่น (ตามค่าสั่นของเครื่อง)"));
        LinearLayout.LayoutParams acp = new LinearLayout.LayoutParams(-1, -2);
        acp.topMargin = dp(16);
        c.addView(ac, acp);

        LinearLayout lc = new LinearLayout(this);
        lc.setOrientation(LinearLayout.VERTICAL);
        lc.setPadding(dp(18), dp(8), dp(18), dp(8));
        lc.setBackground(rr(GLASS, 24, EDGE));
        lc.addView(toggle("stars", true, "ดาวพื้นหลัง", "จุดดาวเล็ก ๆ ทั่วหน้าจอ"));
        lc.addView(toggle("guide", true, "แสดงวิธีใช้ 3 ขั้น", "กล่องวิธีเริ่มใช้ในหน้าหลัก"));
        LinearLayout.LayoutParams lcp = new LinearLayout.LayoutParams(-1, -2);
        lcp.topMargin = dp(16);
        c.addView(lc, lcp);

        final int cnt = getSharedPreferences("lib", 0).getAll().size();
        LinearLayout dc = new LinearLayout(this);
        dc.setOrientation(LinearLayout.VERTICAL);
        dc.setPadding(dp(18), dp(16), dp(18), dp(16));
        dc.setBackground(rr(GLASS, 24, EDGE));
        dc.addView(iconText(Icon.FOLDER, SKYC, "ข้อมูล", 15, WHITE, true));
        TextView dh = text("ไฟล์ที่บันทึกไว้ตอนนี้ " + cnt + " ไฟล์", 12, MUTE, false);
        dh.setPadding(0, dp(2), 0, dp(12));
        dc.addView(dh);
        dc.addView(chipBtn("ลบไฟล์ที่บันทึกไว้ทั้งหมด", 0x44FF4F6B, 0xFFFFC2CC, v -> {
            if (cnt == 0) { toast("ไม่มีไฟล์ให้ลบ"); return; }
            new AlertDialog.Builder(this).setMessage("ลบไฟล์ทั้งหมด " + cnt + " ไฟล์ใช่ไหม")
                .setPositiveButton("ลบ", (d, w) -> {
                    getSharedPreferences("lib", 0).edit().clear().apply();
                    toast("ลบแล้ว");
                    showSettings();
                })
                .setNegativeButton("ยกเลิก", null).show();
        }), new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams dcp = new LinearLayout.LayoutParams(-1, -2);
        dcp.topMargin = dp(16);
        c.addView(dc, dcp);

        final ScrollView sv = lastSv;
        if (sv != null) sv.post(() -> sv.scrollTo(0, keepY));
    }

    private View toggle(final String key, boolean def, String title, String sub) {
        final boolean on = cfg().getBoolean(key, def);
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(10), 0, dp(10));
        LinearLayout tx = new LinearLayout(this);
        tx.setOrientation(LinearLayout.VERTICAL);
        tx.addView(text(title, 14, WHITE, true));
        tx.addView(text(sub, 12, MUTE, false));
        r.addView(tx, new LinearLayout.LayoutParams(0, -2, 1f));
        FrameLayout pill = new FrameLayout(this);
        pill.setBackground(rr(on ? PINK : 0x33FFFFFF, 16, on ? 0 : EDGE));
        View knob = new View(this);
        GradientDrawable kg = new GradientDrawable();
        kg.setShape(GradientDrawable.OVAL);
        kg.setColor(WHITE);
        knob.setBackground(kg);
        FrameLayout.LayoutParams kp = new FrameLayout.LayoutParams(dp(24), dp(24),
            (on ? Gravity.END : Gravity.START) | Gravity.CENTER_VERTICAL);
        kp.leftMargin = dp(4);
        kp.rightMargin = dp(4);
        pill.addView(knob, kp);
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(dp(54), dp(32));
        pp.leftMargin = dp(12);
        r.addView(pill, pp);
        r.setOnClickListener(v -> {
            cfg().edit().putBoolean(key, !on).apply();
            showSettings();
        });
        return r;
    }

    private View stepperRow(final String key, int def, final int min, final int max, final int step,
                            String unit, String title, String sub) {
        final int cur = cfg().getInt(key, def);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, dp(12), 0, dp(6));
        box.addView(text(title, 14, WHITE, true));
        box.addView(text(sub, 12, MUTE, false));
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.addView(sq(Icon.MINUS, false, x -> {
            if (cur > min) { cfg().edit().putInt(key, Math.max(min, cur - step)).apply(); showSettings(); }
        }), new LinearLayout.LayoutParams(dp(44), dp(44)));
        TextView val = text(cur + unit, 20, WHITE, true);
        val.setGravity(Gravity.CENTER);
        r.addView(val, new LinearLayout.LayoutParams(0, -2, 1f));
        r.addView(sq(Icon.PLUS, false, x -> {
            if (cur < max) { cfg().edit().putInt(key, Math.min(max, cur + step)).apply(); showSettings(); }
        }), new LinearLayout.LayoutParams(dp(44), dp(44)));
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
        rp.topMargin = dp(8);
        box.addView(r, rp);
        return box;
    }

    private View chipsRow(final String key, int def, int[] vals, String[] labels, String title, String sub) {
        final int cur = cfg().getInt(key, def);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, dp(12), 0, dp(6));
        box.addView(text(title, 14, WHITE, true));
        box.addView(text(sub, 12, MUTE, false));
        LinearLayout r = new LinearLayout(this);
        for (int i = 0; i < vals.length; i++) {
            final int v = vals[i];
            boolean on = v == cur;
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, -2, 1f);
            cp.rightMargin = dp(i == vals.length - 1 ? 0 : 6);
            r.addView(chipBtn(labels[i], on ? YELLOW : 0x33FFFFFF, on ? INK : WHITE, x -> {
                cfg().edit().putInt(key, v).apply();
                showSettings();
            }), cp);
        }
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
        rp.topMargin = dp(8);
        box.addView(r, rp);
        return box;
    }

    private SharedPreferences acct() { return getSharedPreferences("acct", 0); }

    private void route() {
        inSettings = false;
        SharedPreferences a = acct();
        if (!a.getBoolean("intro", false)) showIntro(0);
        else if (!a.getBoolean("agreed", false)) showTerms();
        else if (a.getString("hash", null) == null) showSignup();
        else render();
    }

    private FrameLayout rootBg() {
        FrameLayout root = new FrameLayout(this);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{BG0, BG1, BG2}));
        if (cfg().getBoolean("stars", true)) root.addView(new Sky(this), new FrameLayout.LayoutParams(-1, -1));
        return root;
    }

    private LinearLayout shell() {
        stopAnims();
        scroll = null;
        getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        FrameLayout root = rootBg();
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        lastSv = sv;
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setPadding(dp(24), dp(40), dp(24), dp(28));
        sv.addView(c, new FrameLayout.LayoutParams(-1, -2));
        root.addView(sv, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        return c;
    }

    private View spacer(float weight) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(0, 0, weight));
        return v;
    }

    private void gradTitle(TextView t) {
        float w = Math.max(dp(40), t.getPaint().measureText(t.getText().toString()));
        t.getPaint().setShader(new LinearGradient(0, 0, w, 0,
            new int[]{0xFFFFFFFF, 0xFFFFC2EA, 0xFFB8E8FF}, null, Shader.TileMode.CLAMP));
    }

    private void showSplash() {
        LinearLayout c = shell();
        c.setGravity(Gravity.CENTER);
        c.addView(new Logo(this), new LinearLayout.LayoutParams(dp(120), dp(120)));
        TextView t = text("Film×Auto", 32, WHITE, true);
        t.setPadding(0, dp(18), 0, dp(4));
        gradTitle(t);
        c.addView(t);
        c.addView(text("กดซ้ำอัตโนมัติ ตามจังหวะของคุณ", 13, MUTE, false));
        c.postDelayed(() -> route(), 1400);
    }

    private void showIntro(final int i) {
        final boolean last = i == SLIDES.length - 1;
        LinearLayout c = shell();
        TextView skip = text("ข้าม", 14, MUTE, true);
        skip.setPadding(dp(12), dp(8), dp(12), dp(8));
        if (last) skip.setVisibility(View.INVISIBLE);
        skip.setOnClickListener(v -> { acct().edit().putBoolean("intro", true).apply(); route(); });
        LinearLayout.LayoutParams sk = new LinearLayout.LayoutParams(-2, -2);
        sk.gravity = Gravity.END;
        c.addView(skip, sk);
        c.addView(spacer(1f));

        FrameLayout art = new FrameLayout(this);
        GradientDrawable ab = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0x55FF6FB5, 0x559B6CFF});
        ab.setShape(GradientDrawable.OVAL);
        ab.setStroke(dp(3), 0xAAFFB3E0);
        art.setBackground(ab);
        art.addView(icon(SLIDE_ICON[i], WHITE), new FrameLayout.LayoutParams(dp(100), dp(100), Gravity.CENTER));
        c.addView(art, new LinearLayout.LayoutParams(dp(210), dp(210)));
        TextView t = text(SLIDES[i][0], 24, WHITE, true);
        t.setPadding(0, dp(28), 0, 0);
        t.setShadowLayer(dp(8), 0, 0, PINK);
        c.addView(t);
        TextView d = text(SLIDES[i][1], 14, MUTE, false);
        d.setGravity(Gravity.CENTER);
        d.setPadding(dp(8), dp(10), dp(8), 0);
        c.addView(d);

        LinearLayout dots = new LinearLayout(this);
        for (int k = 0; k < SLIDES.length; k++) {
            View dot = new View(this);
            dot.setBackground(rr(k == i ? PINK : 0x55FFFFFF, 10, 0));
            LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(dp(k == i ? 22 : 8), dp(8));
            dl.leftMargin = dp(4);
            dl.rightMargin = dp(4);
            dots.addView(dot, dl);
        }
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-2, -2);
        dlp.topMargin = dp(24);
        c.addView(dots, dlp);
        c.addView(spacer(1f));

        LinearLayout nav = new LinearLayout(this);
        if (i > 0) {
            LinearLayout.LayoutParams b1 = new LinearLayout.LayoutParams(0, -2, 1f);
            b1.rightMargin = dp(10);
            TextView back = chipBtn("ย้อนกลับ", 0x33FFFFFF, WHITE, v -> showIntro(i - 1));
            back.setPadding(dp(12), dp(15), dp(12), dp(15));
            nav.addView(back, b1);
        }
        nav.addView(pbtn(last ? "เริ่มเลย" : "ถัดไป", v -> {
            if (last) { acct().edit().putBoolean("intro", true).apply(); route(); }
            else showIntro(i + 1);
        }), new LinearLayout.LayoutParams(0, -2, 1.5f));
        c.addView(nav, new LinearLayout.LayoutParams(-1, -2));
    }

    private void showTerms() {
        LinearLayout c = shell();
        c.addView(new Logo(this), new LinearLayout.LayoutParams(dp(64), dp(64)));
        TextView t = text("ข้อตกลงการใช้งาน", 24, WHITE, true);
        t.setPadding(0, dp(14), 0, dp(2));
        t.setShadowLayer(dp(8), 0, 0, PINK);
        c.addView(t);
        c.addView(text("อ่านสั้น ๆ ก่อนเริ่มใช้นะ", 13, MUTE, false));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(12), dp(18), dp(12));
        card.setBackground(rr(GLASS, 24, EDGE));
        String[] pts = {
            "แอปใช้สิทธิ์การช่วยเหลือพิเศษ (Accessibility) เพื่อแตะ/ลากหน้าจอแทนคุณตามที่อัดไว้เท่านั้น",
            "แอปไม่ขอสิทธิ์อินเทอร์เน็ต ข้อมูลการอัดและบัญชีทั้งหมดอยู่ในเครื่องนี้เท่านั้น",
            "ใช้ด้วยความรับผิดชอบ ไม่ใช้ในทางที่ขัดกฎของแอป เกม หรือบริการอื่น ผู้ใช้รับผิดชอบการใช้งานของตัวเอง",
            "บัญชีเก็บในเครื่องนี้ และถ้าถอนการติดตั้งแอป ข้อมูลจะหาย",
            "ปุ่มลดเสียง = หยุดฉุกเฉิน แอปหยุดเองเมื่อจอดับหรือหมุนจอ"
        };
        for (String s : pts) {
            LinearLayout r = new LinearLayout(this);
            r.setPadding(0, dp(7), 0, dp(7));
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(14), dp(14));
            ip.topMargin = dp(3);
            ip.rightMargin = dp(10);
            r.addView(icon(Icon.SPARK, PINK), ip);
            r.addView(text(s, 13, 0xFFF3EBFF, false), new LinearLayout.LayoutParams(0, -2, 1f));
            card.addView(r);
        }
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
        cp.topMargin = dp(20);
        c.addView(card, cp);

        final boolean[] ok = {false};
        final Icon box = icon(Icon.BOX, WHITE);
        LinearLayout chk = new LinearLayout(this);
        chk.setGravity(Gravity.CENTER_VERTICAL);
        chk.setPadding(dp(4), dp(18), dp(4), dp(18));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(dp(24), dp(24));
        bp.rightMargin = dp(10);
        chk.addView(box, bp);
        chk.addView(text("ฉันอ่านและยอมรับข้อตกลงแล้ว", 14, WHITE, true));
        final TextView go = pbtn("ยอมรับและไปต่อ", v -> {
            if (!ok[0]) { toast("ติ๊กยอมรับก่อนนะ"); return; }
            acct().edit().putBoolean("agreed", true).apply();
            route();
        });
        go.setAlpha(0.4f);
        chk.setOnClickListener(v -> {
            ok[0] = !ok[0];
            box.setType(ok[0] ? Icon.CHECK : Icon.BOX);
            go.setAlpha(ok[0] ? 1f : 0.4f);
        });
        c.addView(chk, new LinearLayout.LayoutParams(-2, -2));
        c.addView(go, new LinearLayout.LayoutParams(-1, -2));
    }

    private void showSignup() {
        LinearLayout c = shell();
        c.addView(new Logo(this), new LinearLayout.LayoutParams(dp(64), dp(64)));
        TextView t = text("สร้างบัญชี", 26, WHITE, true);
        t.setPadding(0, dp(14), 0, dp(2));
        t.setShadowLayer(dp(8), 0, 0, PINK);
        c.addView(t);
        c.addView(text("สมัครครั้งเดียว เก็บไว้ในเครื่องนี้เท่านั้น", 13, MUTE, false));
        final EditText email = field("อีเมล", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        final EditText name = field("ชื่อผู้ใช้", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        final EditText pw = field("รหัสผ่าน (อย่างน้อย 6 ตัว)", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        final EditText pw2 = field("ยืนยันรหัสผ่าน", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        LinearLayout.LayoutParams f1 = new LinearLayout.LayoutParams(-1, -2);
        f1.topMargin = dp(22);
        c.addView(email, f1);
        for (EditText f : new EditText[]{name, pw, pw2}) {
            LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(-1, -2);
            fp.topMargin = dp(12);
            c.addView(f, fp);
        }
        final TextView err = text("", 12, 0xFFFFB4C8, true);
        err.setGravity(Gravity.CENTER);
        err.setPadding(0, dp(12), 0, dp(4));
        c.addView(err, new LinearLayout.LayoutParams(-1, -2));
        c.addView(pbtn("ลงทะเบียน", v -> {
            String e = email.getText().toString().trim();
            String n = name.getText().toString().trim();
            String p = pw.getText().toString();
            if (!e.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) { err.setText("อีเมลไม่ถูกต้อง"); return; }
            if (n.isEmpty()) { err.setText("ใส่ชื่อผู้ใช้ก่อน"); return; }
            if (n.length() > 30) { err.setText("ชื่อผู้ใช้ยาวเกิน 30 ตัวอักษร"); return; }
            if (p.length() < 6) { err.setText("รหัสผ่านต้องมีอย่างน้อย 6 ตัว"); return; }
            if (!p.equals(pw2.getText().toString())) { err.setText("รหัสผ่านสองช่องไม่ตรงกัน"); return; }
            createAccount(e, n, p);
            toast("ยินดีต้อนรับ " + n);
            route();
        }), new LinearLayout.LayoutParams(-1, -2));
    }

    private void createAccount(String email, String name, String pw) {
        java.security.SecureRandom r = new java.security.SecureRandom();
        String salt = Long.toHexString(r.nextLong()) + Long.toHexString(r.nextLong());
        acct().edit().putString("email", email).putString("name", name).putString("salt", salt)
            .putString("hash", hash(salt, pw)).putBoolean("in", true).apply();
    }

    private String hash(String salt, String pw) {
        try {
            javax.crypto.spec.PBEKeySpec spec = new javax.crypto.spec.PBEKeySpec(
                pw.toCharArray(), salt.getBytes("UTF-8"), 20000, 256);
            byte[] b = javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).getEncoded();
            StringBuilder sb = new StringBuilder();
            for (byte x : b) sb.append(String.format("%02x", x));
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    private void render() {
        stopAnims();
        getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_UNSPECIFIED);
        final int keepY = scroll == null ? 0 : scroll.getScrollY();
        final boolean on = ClickService.me != null;
        final String saved = getSharedPreferences("s", 0).getString("info", null);

        col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(20), dp(34), dp(20), dp(32));

        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(new Logo(this), new LinearLayout.LayoutParams(dp(66), dp(66)));
        LinearLayout names = new LinearLayout(this);
        names.setOrientation(LinearLayout.VERTICAL);
        names.setPadding(dp(14), 0, 0, 0);
        TextView title = text("Film×Auto", 29, WHITE, true);
        gradTitle(title);
        names.addView(title);
        names.addView(text("กดซ้ำอัตโนมัติ ตามจังหวะของคุณ", 13, MUTE, false));
        head.addView(names, new LinearLayout.LayoutParams(0, -2, 1f));
        head.addView(sq(Icon.GEAR, false, v -> showSettings()), new LinearLayout.LayoutParams(dp(44), dp(44)));
        add(head, -1, 0);

        String who = acct().getString("name", "");
        if (!who.isEmpty()) {
            addC(iconChip(Icon.USER, MUTE, who, 0x22FFFFFF, MUTE, null), 14);
        }

        LinearLayout chip = iconText(Icon.SPARK, on ? MINT : 0xFFFFC2D6,
            on ? "พร้อมใช้งาน" : "ยังไม่ได้เปิดสิทธิ์ แตะเพื่อเปิด", 13, on ? MINT : 0xFFFFC2D6, true);
        chip.setPadding(dp(16), dp(9), dp(16), dp(9));
        chip.setBackground(rr(on ? 0x332ECC8F : 0x33FF6FB5, 30, on ? 0x887DFFC8 : 0x88FF6FB5));
        chip.setOnClickListener(v -> settings());
        addC(chip, 14);

        FrameLayout hero = new FrameLayout(this);
        hero.setClipChildren(false);
        if (on) {
            for (int i = 0; i < 2; i++) {
                final View ring = new View(this);
                GradientDrawable g = new GradientDrawable();
                g.setShape(GradientDrawable.OVAL);
                g.setColor(0);
                g.setStroke(dp(3), i == 0 ? PINK : CYAN);
                ring.setBackground(g);
                ring.setAlpha(0f);
                hero.addView(ring, new FrameLayout.LayoutParams(dp(176), dp(176), Gravity.CENTER));
                ValueAnimator va = ValueAnimator.ofFloat(0f, 1f);
                va.setDuration(2400);
                va.setRepeatCount(ValueAnimator.INFINITE);
                va.setInterpolator(new LinearInterpolator());
                va.setStartDelay(i * 1200L);
                va.addUpdateListener(an -> {
                    float f = (Float) an.getAnimatedValue();
                    ring.setScaleX(1f + f * 0.5f);
                    ring.setScaleY(1f + f * 0.5f);
                    ring.setAlpha(0.85f * (1f - f));
                });
                va.start();
                anims.add(va);
            }
        }
        LinearLayout btn = new LinearLayout(this);
        btn.setOrientation(LinearLayout.VERTICAL);
        btn.setGravity(Gravity.CENTER);
        btn.setPadding(dp(10), dp(8), dp(10), dp(8));
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            on ? new int[]{PINK, VIOLET} : new int[]{0xFF9C8CC8, 0xFF5E4E92});
        bg.setShape(GradientDrawable.OVAL);
        bg.setStroke(dp(4), 0xEEFFFFFF);
        btn.setBackground(bg);
        btn.setElevation(dp(10));
        TextView b1 = text(on ? "เริ่ม" : "เปิดสิทธิ์", 28, WHITE, true);
        b1.setGravity(Gravity.CENTER);
        b1.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        btn.addView(b1, new LinearLayout.LayoutParams(-1, -2));
        TextView b2 = text(on ? "อัดการกด" : "ก่อนใช้งาน", 13, 0xEEFFFFFF, false);
        b2.setGravity(Gravity.CENTER);
        b2.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        btn.addView(b2, new LinearLayout.LayoutParams(-1, -2));
        btn.setOnTouchListener((v, e) -> {
            int act = e.getActionMasked();
            if (act == MotionEvent.ACTION_DOWN) v.animate().scaleX(0.94f).scaleY(0.94f).setDuration(90).start();
            else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) v.animate().scaleX(1f).scaleY(1f).setDuration(120).start();
            return false;
        });
        btn.setOnClickListener(v -> use(ClickService::showBar));
        hero.addView(btn, new FrameLayout.LayoutParams(dp(176), dp(176), Gravity.CENTER));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(dp(260), dp(260));
        hp.gravity = Gravity.CENTER_HORIZONTAL;
        hp.topMargin = dp(8);
        col.addView(hero, hp);

        LinearLayout cap = iconText(Icon.CHAT, WHITE, "เข้าแอปที่ต้องการ แล้วกดปุ่มอัดบนแถบลอยนะ", 13, WHITE, false);
        cap.setPadding(dp(16), dp(9), dp(16), dp(9));
        cap.setBackground(rr(GLASS, 30, EDGE));
        addC(cap, 0);

        LinearLayout row = new LinearLayout(this);
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, -1, 1f);
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(0, -1, 1f);
        l1.rightMargin = dp(6);
        l2.leftMargin = dp(6);
        row.addView(card(Icon.TARGET, PINK, "คลิกจุดเดียว", "วางจุดเอง ตั้งเวลาเอง", v -> {
            if (saved == null) use(ClickService::single);
            else new AlertDialog.Builder(this).setMessage("จะทับการอัดล่าสุด ทำต่อไหม")
                .setPositiveButton("ทำต่อ", (d, w) -> use(ClickService::single))
                .setNegativeButton("ยกเลิก", null).show();
        }), l1);
        row.addView(card(Icon.STAR, YELLOW, "การอัดล่าสุด", saved == null ? "ยังไม่มีการอัด" : saved,
            v -> use(ClickService::showBar)), l2);
        add(row, -1, 24);

        SharedPreferences mprof = getSharedPreferences("mprof", 0);
        String activeM = getSharedPreferences("mcur", 0).getString("name", null);
        LinearLayout mcard = new LinearLayout(this);
        mcard.setOrientation(LinearLayout.VERTICAL);
        mcard.setPadding(dp(16), dp(14), dp(16), dp(14));
        mcard.setBackground(rr(GLASS, 22, EDGE));
        mcard.addView(iconText(Icon.SPARK, MINT, "มาโคร (หลายโปรไฟล์)", 16, WHITE, true));
        TextView msub = text(activeM == null ? "ยังไม่ได้เลือกโปรไฟล์" : "โปรไฟล์: " + activeM, 12, MUTE, false);
        msub.setPadding(0, dp(2), 0, dp(10));
        mcard.addView(msub);
        LinearLayout macts = new LinearLayout(this);
        macts.addView(gbtn("เปิดแถบมาโคร", v -> use(ClickService::showMacroBar)), new LinearLayout.LayoutParams(0, -2, 1.4f));
        LinearLayout.LayoutParams ma2 = new LinearLayout.LayoutParams(0, -2, 1f);
        ma2.leftMargin = dp(6);
        macts.addView(chipBtn("สร้างโปรไฟล์", 0x33FFFFFF, WHITE, v -> askNewMacroProfile()), ma2);
        mcard.addView(macts, new LinearLayout.LayoutParams(-1, -2));

        List<String> mNames = new ArrayList<>(mprof.getAll().keySet());
        Collections.sort(mNames);
        for (final String mn : mNames) {
            boolean cur = mn.equals(activeM);
            LinearLayout pr = new LinearLayout(this);
            pr.setGravity(Gravity.CENTER_VERTICAL);
            pr.setPadding(dp(12), dp(8), dp(8), dp(8));
            pr.setBackground(rr(cur ? 0x442ED8A3 : 0x22FFFFFF, 14, cur ? MINT : 0));
            TextView pn = text((cur ? "* " : "") + mn, 13, WHITE, cur);
            pn.setSingleLine(true);
            pn.setEllipsize(android.text.TextUtils.TruncateAt.END);
            pr.addView(pn, new LinearLayout.LayoutParams(0, -2, 1f));
            TextView selB = chipBtn("ใช้", 0x33FFFFFF, WHITE, v -> {
                getSharedPreferences("mcur", 0).edit().putString("name", mn).apply();
                if (ClickService.me != null) ClickService.me.switchMacroProfile(mn);
                use(ClickService::showMacroBar);
            });
            LinearLayout.LayoutParams spb = new LinearLayout.LayoutParams(-2, -2);
            spb.leftMargin = dp(6);
            pr.addView(selB, spb);
            TextView renB = chipBtn("แก้ชื่อ", 0x33FFFFFF, WHITE, v -> askRenameMacroProfile(mn));
            LinearLayout.LayoutParams rnb = new LinearLayout.LayoutParams(-2, -2);
            rnb.leftMargin = dp(4);
            pr.addView(renB, rnb);
            TextView delB = chipBtn("ลบ", 0x44FF4F6B, 0xFFFFC2CC, v -> askDeleteMacroProfile(mn));
            LinearLayout.LayoutParams dlb = new LinearLayout.LayoutParams(-2, -2);
            dlb.leftMargin = dp(4);
            pr.addView(delB, dlb);
            LinearLayout.LayoutParams prp = new LinearLayout.LayoutParams(-1, -2);
            prp.topMargin = dp(6);
            mcard.addView(pr, prp);
        }
        add(mcard, -1, 14);

        final int lc = curLoops();
        LinearLayout lcard = new LinearLayout(this);
        lcard.setOrientation(LinearLayout.VERTICAL);
        lcard.setPadding(dp(18), dp(16), dp(18), dp(16));
        lcard.setBackground(rr(GLASS, 24, EDGE));
        lcard.addView(iconText(Icon.LOOP, CYAN, "วนกี่รอบ", 15, WHITE, true));
        TextView lhint = text(lc == 0 ? "วนไปเรื่อย ๆ จนกว่าจะกดหยุด" : "เล่นครบ " + lc + " รอบแล้วหยุดเอง", 12, MUTE, false);
        lhint.setPadding(0, dp(2), 0, dp(12));
        lcard.addView(lhint);
        LinearLayout lr = new LinearLayout(this);
        lr.setGravity(Gravity.CENTER_VERTICAL);
        lr.addView(sq(Icon.MINUS, false, v -> { if (lc > 1) changeLoops(lc - 1); }), new LinearLayout.LayoutParams(dp(48), dp(48)));
        FrameLayout lval = new FrameLayout(this);
        if (lc == 0) {
            lval.addView(icon(Icon.INF, WHITE), new FrameLayout.LayoutParams(dp(44), dp(32), Gravity.CENTER));
        } else {
            TextView lt = text(String.valueOf(lc), 28, WHITE, true);
            lt.setShadowLayer(dp(8), 0, 0, PINK);
            lval.addView(lt, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        }
        lr.addView(lval, new LinearLayout.LayoutParams(0, dp(48), 1f));
        lr.addView(sq(Icon.PLUS, false, v -> changeLoops(lc + 1)), new LinearLayout.LayoutParams(dp(48), dp(48)));
        LinearLayout.LayoutParams inf = new LinearLayout.LayoutParams(dp(48), dp(48));
        inf.leftMargin = dp(10);
        lr.addView(sq(Icon.INF, lc == 0, v -> changeLoops(0)), inf);
        lcard.addView(lr);
        LinearLayout presets = new LinearLayout(this);
        for (int n : new int[]{5, 10, 50, 100}) {
            LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(0, -2, 1f);
            pp.rightMargin = dp(6);
            presets.addView(chipBtn(n + " รอบ", n == lc ? YELLOW : 0x33FFFFFF, n == lc ? INK : WHITE, v -> changeLoops(n)), pp);
        }
        LinearLayout.LayoutParams ppl = new LinearLayout.LayoutParams(-1, -2);
        ppl.topMargin = dp(12);
        lcard.addView(presets, ppl);
        add(lcard, -1, 16);

        LinearLayout libHead = new LinearLayout(this);
        libHead.setGravity(Gravity.CENTER_VERTICAL);
        libHead.addView(iconText(Icon.FOLDER, SKYC, "ไฟล์ที่บันทึกไว้", 15, WHITE, true), new LinearLayout.LayoutParams(0, -2, 1f));
        libHead.addView(gbtn("บันทึกอันปัจจุบัน", v -> askSave()), new LinearLayout.LayoutParams(-2, -2));
        add(libHead, -1, 26);
        SharedPreferences lib = getSharedPreferences("lib", 0);
        List<String> files = new ArrayList<>(lib.getAll().keySet());
        Collections.sort(files);
        if (files.isEmpty()) {
            TextView none = text("ยังไม่มีไฟล์ อัดเสร็จแล้วตั้งชื่อ หรือกดบันทึกเพื่อเก็บไว้ใช้ครั้งหน้า", 12, MUTE, false);
            none.setPadding(0, dp(4), 0, 0);
            add(none, -1, 8);
        }
        for (String n : files) {
            String raw = lib.getString(n, "");
            int nl = raw.indexOf('\n');
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setPadding(dp(16), dp(14), dp(16), dp(14));
            item.setBackground(rr(GLASS, 20, EDGE));
            item.addView(iconText(Icon.FLOWER, PINK, n, 16, WHITE, true));
            item.addView(text(nl > 0 ? raw.substring(0, nl) : "", 12, MUTE, false));
            LinearLayout acts = new LinearLayout(this);
            acts.addView(gbtn("ใช้ไฟล์นี้", v -> useFile(n)), new LinearLayout.LayoutParams(0, -2, 1.4f));
            LinearLayout.LayoutParams a2 = new LinearLayout.LayoutParams(0, -2, 1f);
            a2.leftMargin = dp(6);
            acts.addView(chipBtn("แก้ชื่อ", 0x33FFFFFF, WHITE, v -> askRename(n)), a2);
            LinearLayout.LayoutParams a3 = new LinearLayout.LayoutParams(0, -2, 1f);
            a3.leftMargin = dp(6);
            acts.addView(chipBtn("ลบ", 0x44FF4F6B, 0xFFFFC2CC, v -> askDelete(n)), a3);
            LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(-1, -2);
            ap.topMargin = dp(10);
            item.addView(acts, ap);
            add(item, -1, 10);
        }

        LinearLayout mHead = new LinearLayout(this);
        mHead.setGravity(Gravity.CENTER_VERTICAL);
        mHead.addView(iconText(Icon.LOOP, CYAN, "เล่นหลายไฟล์ต่อกัน", 15, WHITE, true), new LinearLayout.LayoutParams(0, -2, 1f));
        mHead.addView(gbtn("สร้างชุด", v -> editMacro(null)), new LinearLayout.LayoutParams(-2, -2));
        add(mHead, -1, 26);
        SharedPreferences mac = getSharedPreferences("macro", 0);
        List<String> macs = new ArrayList<>(mac.getAll().keySet());
        Collections.sort(macs);
        if (macs.isEmpty()) {
            TextView mnone = text("รวมหลายไฟล์ให้เล่นต่อกันเอง เช่น ไฟล์ A วน 3 รอบ แล้วไฟล์ B วน 5 รอบ", 12, MUTE, false);
            mnone.setPadding(0, dp(4), 0, 0);
            add(mnone, -1, 8);
        }
        for (String n : macs) {
            String[] mls = mac.getString(n, "").split("\n");
            String mlp = mls[0].trim();
            LinearLayout mitem = new LinearLayout(this);
            mitem.setOrientation(LinearLayout.VERTICAL);
            mitem.setPadding(dp(16), dp(14), dp(16), dp(14));
            mitem.setBackground(rr(GLASS, 20, EDGE));
            mitem.addView(iconText(Icon.LOOP, CYAN, n, 16, WHITE, true));
            mitem.addView(text(Math.max(0, mls.length - 1) + " ไฟล์ · "
                + (mlp.isEmpty() || mlp.equals("0") ? "วนไม่จำกัด" : "วนทั้งชุด " + mlp + " รอบ"), 12, MUTE, false));
            LinearLayout macts = new LinearLayout(this);
            macts.addView(gbtn("เล่นชุด", v -> use(c -> c.playMacro(n))), new LinearLayout.LayoutParams(0, -2, 1.4f));
            LinearLayout.LayoutParams m2 = new LinearLayout.LayoutParams(0, -2, 1f);
            m2.leftMargin = dp(6);
            macts.addView(chipBtn("แก้ไข", 0x33FFFFFF, WHITE, v -> editMacro(n)), m2);
            LinearLayout.LayoutParams m3 = new LinearLayout.LayoutParams(0, -2, 1f);
            m3.leftMargin = dp(6);
            macts.addView(chipBtn("ลบ", 0x44FF4F6B, 0xFFFFC2CC, v -> askDeleteMacro(n)), m3);
            LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(-1, -2);
            mp.topMargin = dp(10);
            mitem.addView(macts, mp);
            add(mitem, -1, 10);
        }

        if (cfg().getBoolean("guide", true)) {
            LinearLayout st = new LinearLayout(this);
            st.setOrientation(LinearLayout.VERTICAL);
            st.setPadding(dp(18), dp(16), dp(18), dp(8));
            st.setBackground(rr(0x1AFFFFFF, 24, 0x44FFFFFF));
            st.addView(iconText(Icon.SPARK, YELLOW, "เริ่มใช้ใน 3 ขั้น", 15, WHITE, true));
            st.addView(step(1, "เปิดสิทธิ์การช่วยเหลือพิเศษให้ Film×Auto"));
            st.addView(step(2, "กดปุ่มวงกลมด้านบน แล้วเปิดแอปที่ต้องการ"));
            st.addView(step(3, "กดปุ่มอัด แล้วกดปุ่มเล่นวนซ้ำบนแถบลอย (เลือกไฟล์ที่เซฟไว้ได้จากปุ่มแฟ้ม)"));
            add(st, -1, 16);
        }

        LinearLayout sos = iconText(Icon.STOP, 0xFFFFD54A, "ปุ่มลดเสียง = หยุดฉุกเฉิน", 14, 0xFFFFE9A8, true);
        sos.setGravity(Gravity.CENTER);
        sos.setPadding(dp(16), dp(14), dp(16), dp(14));
        sos.setBackground(rr(0x26FFD54A, 20, 0x66FFD54A));
        add(sos, -1, 16);

        FrameLayout root = rootBg();
        scroll = new ScrollView(this);
        scroll.addView(col);
        root.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        scroll.post(() -> scroll.scrollTo(0, keepY));
    }

    private void askNewMacroProfile() {
        final EditText e = new EditText(this);
        e.setHint("เช่น เกม A - ฟาร์ม");
        e.setSingleLine(true);
        new AlertDialog.Builder(this).setTitle("สร้างโปรไฟล์มาโคร").setView(e)
            .setPositiveButton("สร้าง", (d, w) -> {
                String n = e.getText().toString().trim();
                if (n.isEmpty()) { toast("ใส่ชื่อก่อนนะ"); return; }
                SharedPreferences mp = getSharedPreferences("mprof", 0);
                if (!mp.contains(n)) mp.edit().putString(n, "1,0,0").apply();
                getSharedPreferences("mcur", 0).edit().putString("name", n).apply();
                if (ClickService.me != null) ClickService.me.switchMacroProfile(n);
                render();
            })
            .setNegativeButton("ยกเลิก", null).show();
    }

    private void askRenameMacroProfile(final String old) {
        final EditText e = new EditText(this);
        e.setText(old);
        e.setSingleLine(true);
        new AlertDialog.Builder(this).setTitle("แก้ชื่อโปรไฟล์มาโคร").setView(e)
            .setPositiveButton("ตกลง", (d, w) -> {
                String n = e.getText().toString().trim();
                SharedPreferences mp = getSharedPreferences("mprof", 0);
                String raw = mp.getString(old, null);
                if (n.isEmpty() || raw == null) return;
                mp.edit().remove(old).putString(n, raw).apply();
                SharedPreferences mc = getSharedPreferences("mcur", 0);
                if (old.equals(mc.getString("name", null))) mc.edit().putString("name", n).apply();
                render();
            })
            .setNegativeButton("ยกเลิก", null).show();
    }

    private void askDeleteMacroProfile(final String n) {
        new AlertDialog.Builder(this).setMessage("ลบโปรไฟล์มาโคร " + n + " ใช่ไหม")
            .setPositiveButton("ลบ", (d, w) -> {
                SharedPreferences mp = getSharedPreferences("mprof", 0);
                mp.edit().remove(n).apply();
                SharedPreferences mc = getSharedPreferences("mcur", 0);
                if (n.equals(mc.getString("name", null))) {
                    String next = mp.getAll().isEmpty() ? null : mp.getAll().keySet().iterator().next();
                    mc.edit().putString("name", next).apply();
                }
                render();
            })
            .setNegativeButton("ยกเลิก", null).show();
    }

    private static final String K_LOOPS = "loops", K_INFO = "info", K_STEPS = "data";

    private int curLoops() { return getSharedPreferences("s", 0).getInt(K_LOOPS, 0); }

    private void changeLoops(int n) {
        if (n < 0) n = 0;
        if (n > 9999) n = 9999;
        getSharedPreferences("s", 0).edit().putInt(K_LOOPS, n).apply();
        render();
    }

    private void use(Consumer<ClickService> f) {
        if (ClickService.me == null) {
            new AlertDialog.Builder(this).setMessage("ต้องเปิดสิทธิ์การช่วยเหลือพิเศษให้ Film×Auto ก่อน")
                .setPositiveButton("ไปเปิด", (d, w) -> settings())
                .setNegativeButton("ยกเลิก", null).show();
            return;
        }
        f.accept(ClickService.me);
    }

    private void settings() {
        startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
    }

    private void askSave() {
        final SharedPreferences s = getSharedPreferences("s", 0);
        final String info = s.getString(K_INFO, null);
        final String data = s.getString(K_STEPS, null);
        if (info == null || data == null) { toast("ยังไม่มีการอัดให้บันทึก"); return; }
        final EditText e = new EditText(this);
        e.setHint("ชื่อไฟล์");
        e.setSingleLine(true);
        new AlertDialog.Builder(this).setTitle("บันทึกการอัดนี้").setView(e)
            .setPositiveButton("บันทึก", (d, w) -> {
                String n = e.getText().toString().trim();
                if (n.isEmpty()) { toast("ใส่ชื่อก่อนนะ"); return; }
                getSharedPreferences("lib", 0).edit().putString(n, info + "\n" + data).apply();
                render();
            })
            .setNegativeButton("ยกเลิก", null).show();
    }

    private void useFile(String n) {
        String raw = getSharedPreferences("lib", 0).getString(n, null);
        if (raw == null) return;
        int nl = raw.indexOf('\n');
        String info = nl >= 0 ? raw.substring(0, nl) : raw;
        String steps = nl >= 0 ? raw.substring(nl + 1) : "";
        getSharedPreferences("s", 0).edit().putString(K_INFO, info).putString(K_STEPS, steps).apply();
        if (ClickService.me != null) ClickService.me.loadFrom(n);
        use(ClickService::showBar);
    }

    private void askRename(final String old) {
        final EditText e = new EditText(this);
        e.setText(old);
        e.setSingleLine(true);
        new AlertDialog.Builder(this).setTitle("แก้ชื่อไฟล์").setView(e)
            .setPositiveButton("ตกลง", (d, w) -> {
                String n = e.getText().toString().trim();
                SharedPreferences lib = getSharedPreferences("lib", 0);
                String raw = lib.getString(old, null);
                if (n.isEmpty() || raw == null) return;
                lib.edit().remove(old).putString(n, raw).apply();
                renameInMacros(old, n);
                render();
            })
            .setNegativeButton("ยกเลิก", null).show();
    }

    private void askDelete(final String n) {
        new AlertDialog.Builder(this).setMessage("ลบไฟล์ " + n + " ใช่ไหม")
            .setPositiveButton("ลบ", (d, w) -> {
                getSharedPreferences("lib", 0).edit().remove(n).apply();
                render();
            })
            .setNegativeButton("ยกเลิก", null).show();
    }

    private void askDeleteMacro(final String n) {
        new AlertDialog.Builder(this).setMessage("ลบชุด " + n + " ใช่ไหม (ไฟล์ที่อัดไว้ไม่หาย)")
            .setPositiveButton("ลบ", (d, w) -> {
                getSharedPreferences("macro", 0).edit().remove(n).apply();
                render();
            })
            .setNegativeButton("ยกเลิก", null).show();
    }

    private void renameInMacros(String old, String neu) {
        SharedPreferences mp = getSharedPreferences("macro", 0);
        SharedPreferences.Editor ed = mp.edit();
        for (java.util.Map.Entry<String, ?> en : mp.getAll().entrySet()) {
            String[] ls = String.valueOf(en.getValue()).split("\n", -1);
            boolean changed = false;
            for (int i = 1; i < ls.length; i++) {
                int t = ls[i].indexOf('\t');
                if (t >= 0 && ls[i].substring(t + 1).equals(old)) { ls[i] = ls[i].substring(0, t + 1) + neu; changed = true; }
            }
            if (changed) ed.putString(en.getKey(), android.text.TextUtils.join("\n", ls));
        }
        ed.apply();
    }

    private void editMacro(final String old) {
        final List<String[]> items = new ArrayList<>();
        final int[] ml = {1};
        if (old != null) {
            String[] ls = getSharedPreferences("macro", 0).getString(old, "").split("\n");
            try { ml[0] = Integer.parseInt(ls[0].trim()); } catch (Exception ignored) {}
            for (int i = 1; i < ls.length; i++) {
                String[] a = ls[i].split("\t", 2);
                if (a.length == 2) items.add(a);
            }
        }
        final android.app.Dialog dlg = new android.app.Dialog(this);
        dlg.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(16), dp(18), dp(16));
        GradientDrawable bgd = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{BG0, BG1});
        bgd.setCornerRadius(dp(24));
        bgd.setStroke(dp(1), EDGE);
        box.setBackground(bgd);

        box.addView(iconText(Icon.LOOP, CYAN, old == null ? "สร้างชุด" : "แก้ชุด", 18, WHITE, true));
        final EditText nameIn = field("ชื่อชุด", InputType.TYPE_CLASS_TEXT);
        nameIn.setSingleLine(true);
        if (old != null) nameIn.setText(old);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(-1, -2);
        np.topMargin = dp(12);
        box.addView(nameIn, np);

        TextView lh = text("วนทั้งชุดกี่รอบ", 13, MUTE, false);
        lh.setPadding(0, dp(14), 0, dp(6));
        box.addView(lh);
        final TextView mlv = text("", 18, WHITE, true);
        mlv.setGravity(Gravity.CENTER);
        final Runnable showMl = () -> mlv.setText(ml[0] == 0 ? "ไม่จำกัด" : ml[0] + " รอบ");
        showMl.run();
        LinearLayout mr = new LinearLayout(this);
        mr.setGravity(Gravity.CENTER_VERTICAL);
        mr.addView(sq(Icon.MINUS, false, v -> { if (ml[0] > 1) { ml[0]--; showMl.run(); } else if (ml[0] == 0) { ml[0] = 1; showMl.run(); } }),
            new LinearLayout.LayoutParams(dp(44), dp(44)));
        mr.addView(mlv, new LinearLayout.LayoutParams(0, -2, 1f));
        mr.addView(sq(Icon.PLUS, false, v -> { if (ml[0] < 9999) { ml[0]++; showMl.run(); } }),
            new LinearLayout.LayoutParams(dp(44), dp(44)));
        LinearLayout.LayoutParams infp = new LinearLayout.LayoutParams(dp(44), dp(44));
        infp.leftMargin = dp(8);
        mr.addView(sq(Icon.INF, false, v -> { ml[0] = 0; showMl.run(); }), infp);
        box.addView(mr);

        LinearLayout lhead = new LinearLayout(this);
        lhead.setGravity(Gravity.CENTER_VERTICAL);
        lhead.addView(text("ไฟล์ที่เล่นต่อกัน (เรียงตามลำดับ)", 13, MUTE, false), new LinearLayout.LayoutParams(0, -2, 1f));
        final LinearLayout listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        final Runnable[] refresh = new Runnable[1];
        lhead.addView(gbtn("เพิ่มไฟล์", v -> {
            List<String> names = new ArrayList<>(getSharedPreferences("lib", 0).getAll().keySet());
            Collections.sort(names);
            if (names.isEmpty()) { toast("ยังไม่มีไฟล์ บันทึกไฟล์ก่อนนะ"); return; }
            final String[] arr = names.toArray(new String[0]);
            new AlertDialog.Builder(this).setTitle("เลือกไฟล์").setItems(arr, (d, w) -> {
                items.add(new String[]{"1", arr[w]});
                refresh[0].run();
            }).show();
        }), new LinearLayout.LayoutParams(-2, -2));
        LinearLayout.LayoutParams lhp = new LinearLayout.LayoutParams(-1, -2);
        lhp.topMargin = dp(16);
        box.addView(lhead, lhp);

        refresh[0] = () -> {
            listBox.removeAllViews();
            if (items.isEmpty()) {
                TextView e = text("ยังไม่มีไฟล์ กดเพิ่มไฟล์", 12, MUTE, false);
                e.setPadding(0, dp(10), 0, dp(4));
                listBox.addView(e);
            }
            for (int i = 0; i < items.size(); i++) {
                final int idx = i;
                final String[] it = items.get(i);
                int rounds = 1;
                try { rounds = Math.max(1, Integer.parseInt(it[0].trim())); } catch (Exception ignored) {}
                final int rr0 = rounds;
                LinearLayout card = new LinearLayout(this);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setPadding(dp(12), dp(10), dp(12), dp(10));
                card.setBackground(rr(GLASS, 16, EDGE));
                LinearLayout top = new LinearLayout(this);
                top.setGravity(Gravity.CENTER_VERTICAL);
                TextView nm = text((i + 1) + ".  " + it[1], 14, WHITE, true);
                nm.setSingleLine(true);
                nm.setEllipsize(android.text.TextUtils.TruncateAt.END);
                top.addView(nm, new LinearLayout.LayoutParams(0, -2, 1f));
                for (int k = 0; k < 3; k++) {
                    final int kind = k;
                    String lab = k == 0 ? "ขึ้น" : k == 1 ? "ลง" : "ลบ";
                    TextView cb = chipBtn(lab, k == 2 ? 0x44FF4F6B : 0x33FFFFFF, k == 2 ? 0xFFFFC2CC : WHITE, v -> {
                        if (kind == 0 && idx > 0) Collections.swap(items, idx, idx - 1);
                        else if (kind == 1 && idx < items.size() - 1) Collections.swap(items, idx, idx + 1);
                        else if (kind == 2) items.remove(idx);
                        refresh[0].run();
                    });
                    LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-2, -2);
                    cp.leftMargin = dp(6);
                    top.addView(cb, cp);
                }
                card.addView(top);
                LinearLayout bot = new LinearLayout(this);
                bot.setGravity(Gravity.CENTER_VERTICAL);
                final TextView rv = text(rr0 + " รอบ", 14, WHITE, true);
                rv.setGravity(Gravity.CENTER);
                bot.addView(sq(Icon.MINUS, false, v -> {
                    int cur = Math.max(1, Integer.parseInt(it[0]));
                    if (cur > 1) { it[0] = String.valueOf(cur - 1); rv.setText(it[0] + " รอบ"); }
                }), new LinearLayout.LayoutParams(dp(38), dp(38)));
                bot.addView(rv, new LinearLayout.LayoutParams(dp(90), -2));
                bot.addView(sq(Icon.PLUS, false, v -> {
                    int cur = Math.max(1, Integer.parseInt(it[0]));
                    if (cur < 9999) { it[0] = String.valueOf(cur + 1); rv.setText(it[0] + " รอบ"); }
                }), new LinearLayout.LayoutParams(dp(38), dp(38)));
                LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
                bp.topMargin = dp(8);
                card.addView(bot, bp);
                LinearLayout.LayoutParams cardp = new LinearLayout.LayoutParams(-1, -2);
                cardp.topMargin = dp(8);
                listBox.addView(card, cardp);
            }
        };
        refresh[0].run();
        ScrollView sv = new ScrollView(this);
        sv.addView(listBox);
        int maxH = Math.min(dp(280), getResources().getDisplayMetrics().heightPixels * 45 / 100);
        box.addView(sv, new LinearLayout.LayoutParams(-1, maxH));

        LinearLayout btns = new LinearLayout(this);
        LinearLayout.LayoutParams c1 = new LinearLayout.LayoutParams(0, -2, 1f);
        c1.rightMargin = dp(8);
        btns.addView(chipBtn("ยกเลิก", 0x33FFFFFF, WHITE, v -> dlg.dismiss()), c1);
        btns.addView(pbtn("บันทึก", v -> {
            String n = nameIn.getText().toString().trim();
            if (n.isEmpty()) { toast("ใส่ชื่อชุดก่อนนะ"); return; }
            if (items.isEmpty()) { toast("เพิ่มไฟล์อย่างน้อย 1 ไฟล์"); return; }
            SharedPreferences mp = getSharedPreferences("macro", 0);
            if (mp.contains(n) && !n.equals(old)) { toast("ชื่อนี้มีอยู่แล้ว"); return; }
            StringBuilder sb = new StringBuilder(String.valueOf(ml[0]));
            for (String[] it : items) sb.append('\n').append(it[0]).append('\t').append(it[1]);
            SharedPreferences.Editor ed = mp.edit();
            if (old != null && !old.equals(n)) ed.remove(old);
            ed.putString(n, sb.toString()).apply();
            dlg.dismiss();
            render();
        }), new LinearLayout.LayoutParams(0, -2, 1.5f));
        LinearLayout.LayoutParams bpp = new LinearLayout.LayoutParams(-1, -2);
        bpp.topMargin = dp(14);
        box.addView(btns, bpp);

        dlg.setContentView(box);
        android.view.Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
            int sw = getResources().getDisplayMetrics().widthPixels;
            w.setLayout(Math.min(dp(380), sw - dp(24)), android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        dlg.show();
    }

    private void add(View v, int w, int topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, -2);
        p.topMargin = dp(topDp > 0 ? topDp : 18);
        col.addView(v, p);
    }

    private void addC(View v, int topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.topMargin = dp(topDp > 0 ? topDp : 10);
        p.gravity = Gravity.CENTER_HORIZONTAL;
        col.addView(v, p);
    }

    private int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    private GradientDrawable rr(int color, int rDp, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(rDp));
        if (stroke != 0) g.setStroke(dp(1), stroke);
        return g;
    }

    private TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setLineSpacing(0, 1.15f);
        return t;
    }

    private Icon icon(int type, int color) { return new Icon(this, type, color); }

    private LinearLayout iconText(int type, int ic, String s, int sp, int color, boolean bold) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.addView(icon(type, ic), new LinearLayout.LayoutParams(dp(sp + 6), dp(sp + 6)));
        TextView t = text(s, sp, color, bold);
        t.setPadding(dp(8), 0, 0, 0);
        r.addView(t);
        return r;
    }

    private LinearLayout iconChip(int type, int ic, String s, int bg, int fg, View.OnClickListener l) {
        LinearLayout r = iconText(type, ic, s, 12, fg, true);
        r.setPadding(dp(14), dp(8), dp(14), dp(8));
        r.setBackground(rr(bg, 30, 0));
        if (l != null) r.setOnClickListener(l);
        return r;
    }

    private EditText field(String hint, int type) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setHintTextColor(0x88FFFFFF);
        e.setTextColor(WHITE);
        e.setTextSize(15);
        e.setInputType(type);
        e.setPadding(dp(16), dp(14), dp(16), dp(14));
        e.setBackground(rr(0x26FFFFFF, 16, EDGE));
        return e;
    }

    private TextView pbtn(String s, View.OnClickListener l) {
        TextView t = text(s, 15, WHITE, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(16), dp(15), dp(16), dp(15));
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{PINK, VIOLET});
        g.setCornerRadius(dp(26));
        t.setBackground(g);
        t.setOnClickListener(l);
        return t;
    }

    private TextView chipBtn(String s, int bg, int fg, View.OnClickListener l) {
        TextView t = text(s, 13, fg, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(10), dp(10), dp(10), dp(10));
        t.setBackground(rr(bg, 20, 0));
        t.setOnClickListener(l);
        return t;
    }

    private TextView gbtn(String s, View.OnClickListener l) {
        TextView t = text(s, 13, WHITE, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(12), dp(10), dp(12), dp(10));
        t.setBackground(rr(0x33FF6FB5, 20, 0x88FF6FB5));
        t.setOnClickListener(l);
        return t;
    }

    private View sq(int type, boolean active, View.OnClickListener l) {
        FrameLayout f = new FrameLayout(this);
        f.setBackground(rr(active ? YELLOW : 0x33FFFFFF, 16, active ? 0 : EDGE));
        f.addView(icon(type, active ? INK : WHITE), new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER));
        f.setOnClickListener(l);
        return f;
    }

    private View card(int type, int color, String title, String sub, View.OnClickListener l) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(14), dp(14), dp(14), dp(14));
        c.setBackground(rr(GLASS, 22, EDGE));
        c.addView(icon(type, color), new LinearLayout.LayoutParams(dp(30), dp(30)));
        TextView t = text(title, 15, WHITE, true);
        t.setPadding(0, dp(10), 0, dp(2));
        c.addView(t);
        c.addView(text(sub, 12, MUTE, false));
        c.setOnClickListener(l);
        return c;
    }

    private View step(int n, String s) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(8), 0, dp(8));
        TextView num = text(String.valueOf(n), 13, WHITE, true);
        num.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{PINK, VIOLET});
        g.setShape(GradientDrawable.OVAL);
        num.setBackground(g);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(dp(26), dp(26));
        np.rightMargin = dp(12);
        r.addView(num, np);
        r.addView(text(s, 13, 0xFFF3EBFF, false), new LinearLayout.LayoutParams(0, -2, 1f));
        return r;
    }

    static class Icon extends View {
        static final int REC = 0, LOOP = 1, FOLDER = 2, TARGET = 3, STAR = 4, CHAT = 5, USER = 6,
            FLOWER = 7, SPARK = 8, STOP = 9, MINUS = 10, PLUS = 11, INF = 12, PLAY = 13, CHECK = 14, BOX = 15,
            GEAR = 16;
        private int type;
        private final int color;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        Icon(Context c, int type, int color) {
            super(c);
            this.type = type;
            this.color = color;
        }

        void setType(int t) { type = t; invalidate(); }

        private void stroke(float w) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(w);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
        }

        private void fill() { p.setStyle(Paint.Style.FILL); }

        private void arrow(Canvas c, float deg) {
            double r = Math.toRadians(deg);
            float cx = (float) Math.cos(r), cy = (float) Math.sin(r);
            float px = 50 + 32 * cx, py = 50 + 32 * cy;
            Path a = new Path();
            a.moveTo(px - cy * 14, py + cx * 14);
            a.lineTo(px + cx * 13, py + cy * 13);
            a.lineTo(px - cx * 13, py - cy * 13);
            a.close();
            c.drawPath(a, p);
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            float s = Math.min(w, h) / 100f;
            c.save();
            c.translate((w - 100 * s) / 2f, (h - 100 * s) / 2f);
            c.scale(s, s);
            p.setShader(null);
            p.setColor(color);
            switch (type) {
                case REC:
                    stroke(8); c.drawCircle(50, 50, 38, p);
                    fill(); c.drawCircle(50, 50, 20, p);
                    break;
                case LOOP: {
                    stroke(9);
                    RectF r = new RectF(18, 18, 82, 82);
                    c.drawArc(r, 200, 130, false, p);
                    c.drawArc(r, 20, 130, false, p);
                    fill();
                    arrow(c, 330);
                    arrow(c, 150);
                    break;
                }
                case FOLDER: {
                    fill();
                    c.drawRoundRect(new RectF(10, 22, 44, 44), 6, 6, p);
                    c.drawRoundRect(new RectF(10, 32, 90, 80), 9, 9, p);
                    break;
                }
                case TARGET:
                    stroke(7); c.drawCircle(50, 50, 38, p); c.drawCircle(50, 50, 22, p);
                    fill(); c.drawCircle(50, 50, 8, p);
                    break;
                case STAR: {
                    Path st = new Path();
                    for (int i = 0; i < 10; i++) {
                        double a = Math.toRadians(-90 + i * 36);
                        float rad = i % 2 == 0 ? 44 : 19;
                        float x = 50 + rad * (float) Math.cos(a), y = 54 + rad * (float) Math.sin(a);
                        if (i == 0) st.moveTo(x, y); else st.lineTo(x, y);
                    }
                    st.close();
                    fill();
                    p.setStrokeJoin(Paint.Join.ROUND);
                    c.drawPath(st, p);
                    break;
                }
                case CHAT: {
                    fill();
                    c.drawRoundRect(new RectF(8, 14, 92, 68), 16, 16, p);
                    Path tail = new Path();
                    tail.moveTo(28, 62); tail.lineTo(20, 88); tail.lineTo(52, 64); tail.close();
                    c.drawPath(tail, p);
                    break;
                }
                case USER:
                    fill();
                    c.drawCircle(50, 32, 17, p);
                    c.drawArc(new RectF(18, 56, 82, 112), 180, 180, true, p);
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
                case SPARK: {
                    Path sp = new Path();
                    sp.moveTo(50, 4); sp.lineTo(60, 40); sp.lineTo(96, 50); sp.lineTo(60, 60);
                    sp.lineTo(50, 96); sp.lineTo(40, 60); sp.lineTo(4, 50); sp.lineTo(40, 40);
                    sp.close();
                    fill();
                    c.drawPath(sp, p);
                    break;
                }
                case STOP:
                    stroke(7); c.drawCircle(50, 50, 40, p);
                    fill(); c.drawRoundRect(new RectF(32, 32, 68, 68), 6, 6, p);
                    break;
                case MINUS:
                    stroke(11); c.drawLine(22, 50, 78, 50, p);
                    break;
                case PLUS:
                    stroke(11); c.drawLine(22, 50, 78, 50, p); c.drawLine(50, 22, 50, 78, p);
                    break;
                case INF:
                    stroke(9);
                    c.drawOval(new RectF(6, 28, 54, 72), p);
                    c.drawOval(new RectF(46, 28, 94, 72), p);
                    break;
                case PLAY: {
                    Path tr = new Path();
                    tr.moveTo(28, 14); tr.lineTo(28, 86); tr.lineTo(86, 50); tr.close();
                    fill();
                    c.drawPath(tr, p);
                    break;
                }
                case CHECK: {
                    fill();
                    c.drawRoundRect(new RectF(10, 10, 90, 90), 18, 18, p);
                    p.setColor(0xFF3B1E6E);
                    stroke(11);
                    Path ck = new Path();
                    ck.moveTo(28, 52); ck.lineTo(44, 68); ck.lineTo(74, 32);
                    c.drawPath(ck, p);
                    break;
                }
                case BOX:
                    stroke(7);
                    c.drawRoundRect(new RectF(12, 12, 88, 88), 18, 18, p);
                    break;
                case GEAR: {
                    stroke(9);
                    c.drawCircle(50, 50, 22, p);
                    stroke(11);
                    for (int i = 0; i < 8; i++) {
                        double a = Math.toRadians(i * 45);
                        float cx = (float) Math.cos(a), cy = (float) Math.sin(a);
                        c.drawLine(50 + 32 * cx, 50 + 32 * cy, 50 + 43 * cx, 50 + 43 * cy, p);
                    }
                    break;
                }
                default:
                    break;
            }
            c.restore();
        }
    }

    static class Logo extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        Logo(Context c) { super(c); }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            float s = Math.min(w, h) / 100f;
            c.save();
            c.translate((w - 100 * s) / 2f, (h - 100 * s) / 2f);
            c.scale(s, s);
            p.setStyle(Paint.Style.FILL);
            p.setShader(new RadialGradient(50, 50, 46,
                new int[]{0x66FF6FB5, 0x229B6CFF, 0x00000000}, null, Shader.TileMode.CLAMP));
            c.drawCircle(50, 50, 46, p);
            p.setShader(new SweepGradient(50, 50,
                new int[]{0xFFFF6FB5, 0xFF9B6CFF, 0xFF6FE7FF, 0xFFFF6FB5}, null));
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(10);
            c.drawCircle(50, 50, 38, p);
            p.setShader(null);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFFFFFFF);
            Path cur = new Path();
            cur.moveTo(40, 28); cur.lineTo(40, 70); cur.lineTo(51, 60); cur.lineTo(59, 76);
            cur.lineTo(67, 72); cur.lineTo(59, 57); cur.lineTo(73, 57); cur.close();
            c.drawPath(cur, p);
            c.restore();
        }
    }

    static class Sky extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float[] xs = new float[0], ys = new float[0], rs = new float[0];
        private int[] al = new int[0];

        Sky(Context c) { super(c); }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            Random r = new Random(7);
            int n = 46;
            xs = new float[n]; ys = new float[n]; rs = new float[n]; al = new int[n];
            float d = getResources().getDisplayMetrics().density;
            for (int i = 0; i < n; i++) {
                xs[i] = r.nextFloat() * w;
                ys[i] = r.nextFloat() * h;
                rs[i] = (0.8f + r.nextFloat() * 1.8f) * d;
                al[i] = 70 + r.nextInt(150);
            }
        }

        @Override protected void onDraw(Canvas c) {
            p.setStyle(Paint.Style.FILL);
            for (int i = 0; i < xs.length; i++) {
                p.setColor((al[i] << 24) | 0xFFFFFF);
                c.drawCircle(xs[i], ys[i], rs[i], p);
            }
        }
    }
}
