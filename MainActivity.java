package com.myapp.autoclick;

import android.animation.Animator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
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
    private static final int PINK = 0xFFFF6FB5, VIOLET = 0xFF9B6CFF, CYAN = 0xFF6FE7FF, YELLOW = 0xFFFFE27A, MINT = 0xFF7DFFC8;
    private static final int WHITE = 0xFFFFFFFF, MUTE = 0xFFE9DCFF, INK = 0xFF3B1E6E;
    private static final int GLASS = 0x26FFFFFF, EDGE = 0x66FFB3E0;
    private static final String[][] SLIDES = {
        {"🎬", "อัดการกด", "แตะ ลาก ปัดหน้าจอ แล้วแอปจะจำจังหวะและเวลารอให้ครบ"},
        {"🔁", "เล่นวนซ้ำ", "ตั้งจำนวนรอบได้ถึง 9999 หรือวนไม่จำกัด กดปุ่มลดเสียงเพื่อหยุดฉุกเฉิน"},
        {"📂", "เก็บเป็นไฟล์", "ตั้งชื่อการอัดไว้ใช้ซ้ำ และเลือกไฟล์จากแถบลอยได้โดยไม่ต้องกลับมาที่แอป"}
    };
    private static boolean splashDone;
    private final List<Animator> anims = new ArrayList<>();
    private LinearLayout col;
    private ScrollView scroll;

    @Override protected void onResume() {
        super.onResume();
        getWindow().setStatusBarColor(0xFF241554);
        getWindow().setNavigationBarColor(0xFFC4559E);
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

    // ================= ขั้นตอนเข้าใช้งาน: สแปลช > แนะนำ > ข้อตกลง > สมัคร/ล็อกอิน =================

    private SharedPreferences acct() { return getSharedPreferences("acct", 0); }

    private void route() {
        SharedPreferences a = acct();
        if (!a.getBoolean("intro", false)) showIntro(0);
        else if (!a.getBoolean("agreed", false)) showTerms();
        else if (a.getString("hash", null) == null) showSignup();
        else if (!a.getBoolean("in", false)) showLogin();
        else render();
    }

    private LinearLayout shell() {
        stopAnims();
        scroll = null;
        getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        FrameLayout root = new FrameLayout(this);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0xFF241554, 0xFF5A33A0, 0xFFC4559E}));
        root.addView(new Sky(this), new FrameLayout.LayoutParams(-1, -1));
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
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
        t.getPaint().setShader(new LinearGradient(0, 0, dp(170), 0,
            new int[]{0xFFFFFFFF, 0xFFFFC2EA, 0xFFB8E8FF}, null, Shader.TileMode.CLAMP));
        t.setShadowLayer(dp(10), 0, 0, PINK);
    }

    private void showSplash() {
        LinearLayout c = shell();
        c.setGravity(Gravity.CENTER);
        c.addView(new Logo(this), new LinearLayout.LayoutParams(dp(120), dp(120)));
        TextView t = text("filmauto", 32, WHITE, true);
        t.setPadding(0, dp(18), 0, dp(4));
        gradTitle(t);
        c.addView(t);
        c.addView(text("กดซ้ำอัตโนมัติ ตามจังหวะของคุณ ♪", 13, MUTE, false));
        c.postDelayed(() -> route(), 1400);
    }

    private void showIntro(final int i) {
        final boolean last = i == SLIDES.length - 1;
        LinearLayout c = shell();
        TextView skip = text(last ? " " : "ข้าม ›", 14, MUTE, true);
        skip.setPadding(dp(12), dp(8), dp(12), dp(8));
        skip.setOnClickListener(v -> { acct().edit().putBoolean("intro", true).apply(); route(); });
        LinearLayout.LayoutParams sk = new LinearLayout.LayoutParams(-2, -2);
        sk.gravity = Gravity.END;
        c.addView(skip, sk);
        c.addView(spacer(1f));

        TextView art = text(SLIDES[i][0], 76, WHITE, false);
        art.setGravity(Gravity.CENTER);
        GradientDrawable ab = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0x55FF6FB5, 0x559B6CFF});
        ab.setShape(GradientDrawable.OVAL);
        ab.setStroke(dp(3), 0xAAFFB3E0);
        art.setBackground(ab);
        c.addView(art, new LinearLayout.LayoutParams(dp(210), dp(210)));
        TextView t = text(SLIDES[i][1], 24, WHITE, true);
        t.setPadding(0, dp(28), 0, 0);
        t.setShadowLayer(dp(8), 0, 0, PINK);
        c.addView(t);
        TextView d = text(SLIDES[i][2], 14, MUTE, false);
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
            TextView back = chipBtn("‹ ย้อนกลับ", 0x33FFFFFF, WHITE, v -> showIntro(i - 1));
            back.setPadding(dp(12), dp(15), dp(12), dp(15));
            nav.addView(back, b1);
        }
        nav.addView(pbtn(last ? "เริ่มเลย ✨" : "ถัดไป ›", v -> {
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
            "บัญชีเก็บในเครื่องนี้ กู้รหัสผ่านไม่ได้ และถ้าถอนการติดตั้งแอป ข้อมูลจะหาย",
            "ปุ่มลดเสียง = หยุดฉุกเฉิน แอปหยุดเองเมื่อจอดับหรือหมุนจอ"
        };
        for (String s : pts) {
            TextView tv = text("✦ " + s, 13, 0xFFF3EBFF, false);
            tv.setPadding(0, dp(7), 0, dp(7));
            card.addView(tv);
        }
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
        cp.topMargin = dp(20);
        c.addView(card, cp);

        final boolean[] ok = {false};
        final TextView chk = text("☐  ฉันอ่านและยอมรับข้อตกลงแล้ว", 14, WHITE, true);
        chk.setPadding(dp(4), dp(18), dp(4), dp(18));
        final TextView go = pbtn("ยอมรับและไปต่อ", v -> {
            if (!ok[0]) { toast("ติ๊กยอมรับก่อนนะ"); return; }
            acct().edit().putBoolean("agreed", true).apply();
            route();
        });
        go.setAlpha(0.4f);
        chk.setOnClickListener(v -> {
            ok[0] = !ok[0];
            chk.setText((ok[0] ? "☑" : "☐") + "  ฉันอ่านและยอมรับข้อตกลงแล้ว");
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
        c.addView(text("เก็บไว้ในเครื่องนี้เท่านั้น", 13, MUTE, false));
        final EditText email = field("อีเมล", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        final EditText name = field("ชื่อผู้ใช้", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        final EditText pw = field("รหัสผ่าน (อย่างน้อย 6 ตัว)", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        final EditText pw2 = field("ยืนยันรหัสผ่าน", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        LinearLayout.LayoutParams f1 = new LinearLayout.LayoutParams(-1, -2);
        f1.topMargin = dp(22);
        c.addView(email, f1);
        for (EditText e : new EditText[]{name, pw, pw2}) {
            LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(-1, -2);
            fp.topMargin = dp(12);
            c.addView(e, fp);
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
            toast("ยินดีต้อนรับ " + n + " 🌸");
            route();
        }), new LinearLayout.LayoutParams(-1, -2));
    }

    private void showLogin() {
        final SharedPreferences a = acct();
        LinearLayout c = shell();
        c.addView(new Logo(this), new LinearLayout.LayoutParams(dp(64), dp(64)));
        TextView t = text("เข้าสู่ระบบ", 26, WHITE, true);
        t.setPadding(0, dp(14), 0, dp(2));
        t.setShadowLayer(dp(8), 0, 0, PINK);
        c.addView(t);
        c.addView(text("ยินดีต้อนรับกลับ " + a.getString("name", ""), 13, MUTE, false));
        final EditText email = field("อีเมล", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        email.setText(a.getString("email", ""));
        final EditText pw = field("รหัสผ่าน", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        LinearLayout.LayoutParams f1 = new LinearLayout.LayoutParams(-1, -2);
        f1.topMargin = dp(22);
        c.addView(email, f1);
        LinearLayout.LayoutParams f2 = new LinearLayout.LayoutParams(-1, -2);
        f2.topMargin = dp(12);
        c.addView(pw, f2);
        final TextView err = text("", 12, 0xFFFFB4C8, true);
        err.setGravity(Gravity.CENTER);
        err.setPadding(0, dp(12), 0, dp(4));
        c.addView(err, new LinearLayout.LayoutParams(-1, -2));
        c.addView(pbtn("เข้าสู่ระบบ", v -> {
            String e = email.getText().toString().trim();
            String p = pw.getText().toString();
            boolean ok = e.equalsIgnoreCase(a.getString("email", ""))
                && hash(a.getString("salt", ""), p).equals(a.getString("hash", ""));
            if (!ok) { err.setText("อีเมลหรือรหัสผ่านไม่ถูกต้อง"); return; }
            a.edit().putBoolean("in", true).apply();
            route();
        }), new LinearLayout.LayoutParams(-1, -2));
        TextView forgot = text("ลืมรหัสผ่าน?", 13, MUTE, true);
        forgot.setPadding(dp(12), dp(18), dp(12), dp(8));
        forgot.setOnClickListener(v -> new AlertDialog.Builder(this)
            .setTitle("ลืมรหัสผ่าน")
            .setMessage("บัญชีเก็บในเครื่องนี้ จึงกู้รหัสเดิมไม่ได้ แต่รีเซ็ตแล้วสร้างบัญชีใหม่ได้ ไฟล์ที่อัดไว้จะไม่หาย")
            .setPositiveButton("รีเซ็ตบัญชี", (d, w) -> {
                a.edit().remove("email").remove("name").remove("salt").remove("hash").remove("in").apply();
                route();
            })
            .setNegativeButton("ยกเลิก", null).show());
        c.addView(forgot, new LinearLayout.LayoutParams(-2, -2));
    }

    private void createAccount(String email, String name, String pw) {
        java.security.SecureRandom r = new java.security.SecureRandom();
        String salt = Long.toHexString(r.nextLong()) + Long.toHexString(r.nextLong());
        acct().edit().putString("email", email).putString("name", name).putString("salt", salt)
            .putString("hash", hash(salt, pw)).putBoolean("in", true).apply();
    }

    // เก็บเฉพาะค่าแฮชของรหัสผ่าน ไม่เก็บรหัสจริง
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

    private void askLogout() {
        new AlertDialog.Builder(this).setMessage("ออกจากระบบใช่ไหม")
            .setPositiveButton("ออกจากระบบ", (d, w) -> {
                acct().edit().putBoolean("in", false).apply();
                route();
            })
            .setNegativeButton("ยกเลิก", null).show();
    }

    // ================= หน้าหลัก =================

    private void render() {
        stopAnims();
        getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_UNSPECIFIED);
        final int keepY = scroll == null ? 0 : scroll.getScrollY();
        final boolean on = ClickService.me != null;
        final String saved = getSharedPreferences("s", 0).getString("info", null);

        col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(20), dp(34), dp(20), dp(32));

        // หัวแอป
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(new Logo(this), new LinearLayout.LayoutParams(dp(66), dp(66)));
        LinearLayout names = new LinearLayout(this);
        names.setOrientation(LinearLayout.VERTICAL);
        names.setPadding(dp(14), 0, 0, 0);
        TextView title = text("filmauto", 29, WHITE, true);
        gradTitle(title);
        names.addView(title);
        names.addView(text("กดซ้ำอัตโนมัติ ตามจังหวะของคุณ ♪", 13, MUTE, false));
        head.addView(names);
        add(head, -1, 0);

        String who = acct().getString("name", "");
        if (!who.isEmpty()) {
            TextView me = chipBtn("👤 " + who + " · ออกจากระบบ", 0x22FFFFFF, MUTE, v -> askLogout());
            addC(me, 14);
        }

        // สถานะสิทธิ์
        TextView chip = text(on ? "✦  พร้อมใช้งาน" : "✦  ยังไม่ได้เปิดสิทธิ์ · แตะเพื่อเปิด", 13,
            on ? MINT : 0xFFFFC2D6, true);
        chip.setPadding(dp(16), dp(9), dp(16), dp(9));
        chip.setBackground(rr(on ? 0x332ECC8F : 0x33FF6FB5, 30, on ? 0x887DFFC8 : 0x88FF6FB5));
        chip.setOnClickListener(v -> settings());
        addC(chip, 14);

        // ปุ่มกลาง มีคลื่นกระเพื่อม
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
                va.addUpdateListener(a -> {
                    float f = (Float) a.getAnimatedValue();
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
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            on ? new int[]{0xFFFF8AD0, 0xFF9B6CFF} : new int[]{0xFF9C8CC8, 0xFF5E4E92});
        bg.setShape(GradientDrawable.OVAL);
        bg.setStroke(dp(4), 0xEEFFFFFF);
        btn.setBackground(bg);
        btn.setElevation(dp(10));
        btn.addView(text(on ? "เริ่ม" : "เปิดสิทธิ์", 30, WHITE, true));
        btn.addView(text(on ? "✦ อัดการกด ✦" : "ก่อนใช้งาน", 13, 0xEEFFFFFF, false));
        btn.setOnTouchListener((v, e) -> {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) v.animate().scaleX(0.94f).scaleY(0.94f).setDuration(90).start();
            else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) v.animate().scaleX(1f).scaleY(1f).setDuration(120).start();
            return false;
        });
        btn.setOnClickListener(v -> use(ClickService::showBar));
        hero.addView(btn, new FrameLayout.LayoutParams(dp(176), dp(176), Gravity.CENTER));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(dp(260), dp(260));
        hp.gravity = Gravity.CENTER_HORIZONTAL;
        hp.topMargin = dp(8);
        col.addView(hero, hp);

        TextView cap = text("💬 เข้าแอปที่ต้องการ แล้วกด ● บนแถบลอยนะ", 13, WHITE, false);
        cap.setPadding(dp(16), dp(9), dp(16), dp(9));
        cap.setBackground(rr(GLASS, 30, EDGE));
        addC(cap, 0);

        // โหมดอื่น
        LinearLayout row = new LinearLayout(this);
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, -1, 1f);
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(0, -1, 1f);
        l1.rightMargin = dp(6);
        l2.leftMargin = dp(6);
        row.addView(card("🎯", "คลิกจุดเดียว", "วางจุดเอง ตั้งเวลาเอง", v -> {
            if (saved == null) use(ClickService::single);
            else new AlertDialog.Builder(this).setMessage("จะทับการอัดล่าสุด ทำต่อไหม")
                .setPositiveButton("ทำต่อ", (d, w) -> use(ClickService::single))
                .setNegativeButton("ยกเลิก", null).show();
        }), l1);
        row.addView(card("🌟", "การอัดล่าสุด", saved == null ? "ยังไม่มีการอัด" : saved,
            v -> use(ClickService::showBar)), l2);
        add(row, -1, 24);

        // จำนวนรอบ
        final int lc = curLoops();
        LinearLayout lcard = new LinearLayout(this);
        lcard.setOrientation(LinearLayout.VERTICAL);
        lcard.setPadding(dp(18), dp(16), dp(18), dp(16));
        lcard.setBackground(rr(GLASS, 24, EDGE));
        lcard.addView(text("🔁 วนกี่รอบ", 15, WHITE, true));
        TextView lhint = text(lc == 0 ? "วนไปเรื่อย ๆ จนกว่าจะกดหยุด" : "เล่นครบ " + lc + " รอบแล้วหยุดเอง", 12, MUTE, false);
        lhint.setPadding(0, dp(2), 0, dp(12));
        lcard.addView(lhint);
        LinearLayout lr = new LinearLayout(this);
        lr.setGravity(Gravity.CENTER_VERTICAL);
        lr.addView(sq("−", false, v -> { if (lc > 1) changeLoops(lc - 1); }), new LinearLayout.LayoutParams(dp(48), dp(48)));
        TextView lval = text(lc == 0 ? "∞" : String.valueOf(lc), 28, WHITE, true);
        lval.setGravity(Gravity.CENTER);
        lval.setShadowLayer(dp(8), 0, 0, PINK);
        lr.addView(lval, new LinearLayout.LayoutParams(0, -2, 1f));
        lr.addView(sq("+", false, v -> changeLoops(lc + 1)), new LinearLayout.LayoutParams(dp(48), dp(48)));
        LinearLayout.LayoutParams inf = new LinearLayout.LayoutParams(dp(48), dp(48));
        inf.leftMargin = dp(10);
        lr.addView(sq("∞", lc == 0, v -> changeLoops(0)), inf);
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

        // ไฟล์ที่บันทึกไว้
        LinearLayout libHead = new LinearLayout(this);
        libHead.setGravity(Gravity.CENTER_VERTICAL);
        libHead.addView(text("📂 ไฟล์ที่บันทึกไว้", 15, WHITE, true), new LinearLayout.LayoutParams(0, -2, 1f));
        libHead.addView(gbtn("＋ บันทึกอันปัจจุบัน", v -> askSave()), new LinearLayout.LayoutParams(-2, -2));
        add(libHead, -1, 26);
        SharedPreferences lib = getSharedPreferences("lib", 0);
        List<String> files = new ArrayList<>(lib.getAll().keySet());
        Collections.sort(files);
        if (files.isEmpty()) {
            TextView none = text("ยังไม่มีไฟล์ อัดเสร็จแล้วตั้งชื่อ หรือกด ＋ เพื่อเก็บไว้ใช้ครั้งหน้า", 12, MUTE, false);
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
            item.addView(text("🌸 " + n, 16, WHITE, true));
            item.addView(text(nl > 0 ? raw.substring(0, nl) : "", 12, MUTE, false));
            LinearLayout acts = new LinearLayout(this);
            acts.addView(gbtn("▶ ใช้ไฟล์นี้", v -> useFile(n)), new LinearLayout.LayoutParams(0, -2, 1.4f));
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

        // 3 ขั้น
        LinearLayout st = new LinearLayout(this);
        st.setOrientation(LinearLayout.VERTICAL);
        st.setPadding(dp(18), dp(16), dp(18), dp(8));
        st.setBackground(rr(0x1AFFFFFF, 24, 0x44FFFFFF));
        st.addView(text("✨ เริ่มใช้ใน 3 ขั้น", 15, WHITE, true));
        st.addView(step(1, "เปิดสิทธิ์การช่วยเหลือพิเศษให้ filmauto"));
        st.addView(step(2, "กดปุ่มวงกลมด้านบน แล้วเปิดแอปที่ต้องการ"));
        st.addView(step(3, "กด ● อัด แล้วกด ▶ เล่นวนซ้ำ (📂 เลือกไฟล์ที่เซฟไว้ได้)"));
        add(st, -1, 16);

        // หยุดฉุกเฉิน
        TextView sos = text("🛑  ปุ่มลดเสียง = หยุดฉุกเฉิน", 14, 0xFFFFE9A8, true);
        sos.setGravity(Gravity.CENTER);
        sos.setPadding(dp(16), dp(14), dp(16), dp(14));
        sos.setBackground(rr(0x26FFD54A, 20, 0x66FFD54A));
        add(sos, -1, 16);

        FrameLayout root = new FrameLayout(this);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0xFF241554, 0xFF5A33A0, 0xFFC4559E}));
        root.addView(new Sky(this), new FrameLayout.LayoutParams(-1, -1));
        scroll = new ScrollView(this);
        scroll.addView(col);
        root.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        scroll.post(() -> scroll.scrollTo(0, keepY));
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

    private LinearLayout card(String icon, String title, String sub, View.OnClickListener l) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(16), dp(16), dp(16), dp(16));
        c.setBackground(rr(GLASS, 24, EDGE));
        c.addView(text(icon, 26, WHITE, false));
        TextView t = text(title, 16, WHITE, true);
        t.setPadding(0, dp(8), 0, dp(2));
        c.addView(t);
        c.addView(text(sub, 12, MUTE, false));
        c.setOnClickListener(l);
        return c;
    }

    private LinearLayout step(int n, String s) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(10), 0, dp(10));
        TextView b = text(String.valueOf(n), 13, WHITE, true);
        b.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{PINK, VIOLET});
        bg.setShape(GradientDrawable.OVAL);
        b.setBackground(bg);
        r.addView(b, new LinearLayout.LayoutParams(dp(26), dp(26)));
        TextView t = text(s, 13, 0xFFEFE6FF, false);
        t.setPadding(dp(12), 0, 0, 0);
        r.addView(t);
        return r;
    }

    private TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private GradientDrawable rr(int fill, int radius, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(radius));
        if (stroke != 0) g.setStroke(dp(1), stroke);
        return g;
    }

    private int curLoops() {
        if (ClickService.me != null) return ClickService.me.loops();
        String d = getSharedPreferences("s", 0).getString("data", "");
        String[] h = d.split("\n")[0].split(",");
        try { return h.length > 2 ? Integer.parseInt(h[2]) : 0; } catch (Exception e) { return 0; }
    }

    private void changeLoops(int n) {
        n = Math.max(0, Math.min(9999, n));
        if (ClickService.me != null) ClickService.me.setLoops(n);
        else setLoopsPref(n);
        render();
    }

    // ตั้งจำนวนรอบได้แม้ยังไม่เปิดสิทธิ์ (แก้ header ในข้อมูลที่เก็บไว้)
    private void setLoopsPref(int n) {
        SharedPreferences sp = getSharedPreferences("s", 0);
        String d = sp.getString("data", "");
        SharedPreferences.Editor ed = sp.edit();
        if (d.isEmpty()) {
            ed.putString("data", "0,0," + n);
        } else {
            int nl = d.indexOf('\n');
            String head = nl < 0 ? d : d.substring(0, nl);
            String rest = nl < 0 ? "" : d.substring(nl);
            String[] h = head.split(",");
            ed.putString("data", h[0] + "," + (h.length > 1 ? h[1] : "0") + "," + n + rest);
            String inf = sp.getString("info", null);
            int cut = inf == null ? -1 : inf.lastIndexOf(" · ");
            if (cut > 0) ed.putString("info", inf.substring(0, cut) + " · " + (n == 0 ? "วนไม่จำกัด" : "วน " + n + " รอบ"));
        }
        ed.apply();
    }

    private void askSave() {
        if (getSharedPreferences("s", 0).getString("info", null) == null) {
            toast("ยังไม่มีการอัด กด เริ่ม แล้วอัดก่อน");
            return;
        }
        final EditText in = new EditText(this);
        in.setSingleLine(true);
        in.setHint("ตั้งชื่อไฟล์ เช่น ฟาร์มเกม");
        new AlertDialog.Builder(this).setTitle("บันทึกเป็นไฟล์").setView(in)
            .setPositiveButton("บันทึก", (d, w) -> trySave(in.getText().toString().trim()))
            .setNegativeButton("ยกเลิก", null).show();
    }

    private void trySave(String name) {
        if (name.isEmpty()) { toast("ใส่ชื่อก่อน"); return; }
        final String n = name.length() > 40 ? name.substring(0, 40) : name;
        if (getSharedPreferences("lib", 0).contains(n)) {
            new AlertDialog.Builder(this).setMessage("มีไฟล์ชื่อ \"" + n + "\" อยู่แล้ว ทับไหม")
                .setPositiveButton("ทับ", (d, w) -> saveNow(n))
                .setNegativeButton("ยกเลิก", null).show();
        } else {
            saveNow(n);
        }
    }

    private void saveNow(String n) {
        SharedPreferences sp = getSharedPreferences("s", 0);
        String info = sp.getString("info", null);
        String data = sp.getString("data", "");
        if (info == null || data.isEmpty()) { toast("ยังไม่มีการอัด"); return; }
        getSharedPreferences("lib", 0).edit().putString(n, info + "\n" + data).apply();
        toast("บันทึก \"" + n + "\" แล้ว");
        render();
    }

    private void useFile(String n) {
        if (ClickService.me != null) {
            if (ClickService.me.loadFrom(n)) {
                toast("เลือก \"" + n + "\" แล้ว กด ▶ บนแถบเพื่อเล่น");
                use(ClickService::showBar);
            }
            return;
        }
        String raw = getSharedPreferences("lib", 0).getString(n, null);
        if (raw == null) return;
        int nl = raw.indexOf('\n');
        if (nl < 0) return;
        getSharedPreferences("s", 0).edit().putString("info", raw.substring(0, nl)).putString("data", raw.substring(nl + 1)).apply();
        toast("เลือก \"" + n + "\" แล้ว เปิดสิทธิ์ก่อนใช้งานนะ");
        settings();
    }

    private void askRename(String old) {
        final EditText in = new EditText(this);
        in.setSingleLine(true);
        in.setText(old);
        in.setSelection(old.length());
        new AlertDialog.Builder(this).setTitle("แก้ชื่อไฟล์").setView(in)
            .setPositiveButton("ตกลง", (d, w) -> rename(old, in.getText().toString().trim()))
            .setNegativeButton("ยกเลิก", null).show();
    }

    private void rename(String old, String nw) {
        if (nw.isEmpty() || nw.equals(old)) return;
        if (nw.length() > 40) nw = nw.substring(0, 40);
        SharedPreferences lib = getSharedPreferences("lib", 0);
        if (lib.contains(nw)) { toast("มีชื่อนี้อยู่แล้ว"); return; }
        String v = lib.getString(old, null);
        if (v == null) return;
        lib.edit().remove(old).putString(nw, v).apply();
        render();
    }

    private void askDelete(String n) {
        new AlertDialog.Builder(this).setMessage("ลบไฟล์ \"" + n + "\" ใช่ไหม")
            .setPositiveButton("ลบ", (d, w) -> {
                getSharedPreferences("lib", 0).edit().remove(n).apply();
                render();
            })
            .setNegativeButton("ยกเลิก", null).show();
    }

    private TextView sq(String s, boolean hot, View.OnClickListener l) {
        TextView t = text(s, 20, hot ? INK : WHITE, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(rr(hot ? YELLOW : 0x33FFFFFF, 16, 0));
        t.setOnClickListener(l);
        return t;
    }

    private TextView chipBtn(String s, int bg, int fg, View.OnClickListener l) {
        TextView t = text(s, 13, fg, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(12), dp(10), dp(12), dp(10));
        t.setBackground(rr(bg, 14, 0));
        t.setOnClickListener(l);
        return t;
    }

    private TextView gbtn(String s, View.OnClickListener l) {
        TextView t = text(s, 13, WHITE, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(12), dp(10), dp(12), dp(10));
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{PINK, VIOLET});
        g.setCornerRadius(dp(14));
        t.setBackground(g);
        t.setOnClickListener(l);
        return t;
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    private void use(Consumer<ClickService> action) {
        if (ClickService.me == null) { settings(); return; }
        action.accept(ClickService.me);
        moveTaskToBack(true);
    }

    private void settings() { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    // โลโก้หัวแอป: รูปวงกลม + วงแหวนไล่สีเรืองแสง
    static class Logo extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Bitmap art;
        Logo(Context c) {
            super(c);
            art = BitmapFactory.decodeResource(c.getResources(), R.drawable.ic_fg_photo);
        }
        @Override protected void onDraw(Canvas cv) {
            float w = getWidth(), r = w / 2f, ring = w * 0.07f;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(ring);
            p.setShader(new SweepGradient(r, r, new int[]{PINK, CYAN, YELLOW, PINK}, null));
            cv.drawCircle(r, r, r - ring / 2f, p);
            p.setShader(null);
            p.setStyle(Paint.Style.FILL);
            Path clip = new Path();
            clip.addCircle(r, r, r - ring, Path.Direction.CW);
            cv.save();
            cv.clipPath(clip);
            p.setColor(INK);
            cv.drawRect(0, 0, w, w, p);
            if (art != null) cv.drawBitmap(art, null, new RectF(-w * 0.25f, -w * 0.25f, w * 1.25f, w * 1.25f), p);
            cv.restore();
        }
    }

    // ฉากหลัง: กลีบซากุระร่วง + ดาวระยิบ
    static class Sky extends View {
        private static final int PETALS = 18, STARS = 12;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rf = new RectF();
        private final Path star = new Path();
        private final float[] pt = new float[PETALS * 6];
        private final float[] st = new float[STARS * 4];

        Sky(Context c) {
            super(c);
            Random r = new Random(11);
            for (int i = 0; i < PETALS; i++) {
                pt[i * 6] = r.nextFloat();
                pt[i * 6 + 1] = r.nextFloat();
                pt[i * 6 + 2] = 0.03f + r.nextFloat() * 0.05f;
                pt[i * 6 + 3] = 0.02f + r.nextFloat() * 0.05f;
                pt[i * 6 + 4] = r.nextFloat() * 6.28f;
                pt[i * 6 + 5] = 0.5f + r.nextFloat() * 0.7f;
            }
            for (int i = 0; i < STARS; i++) {
                st[i * 4] = r.nextFloat();
                st[i * 4 + 1] = r.nextFloat();
                st[i * 4 + 2] = r.nextFloat() * 6.28f;
                st[i * 4 + 3] = 0.5f + r.nextFloat() * 0.9f;
            }
        }

        @Override protected void onDraw(Canvas cv) {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            float d = getResources().getDisplayMetrics().density;
            float t = (SystemClock.uptimeMillis() % 1000000L) / 1000f;
            p.setStyle(Paint.Style.FILL);
            for (int i = 0; i < STARS; i++) {
                float al = 0.5f + 0.5f * (float) Math.sin(t * 1.6f + st[i * 4 + 2]);
                float rr = st[i * 4 + 3] * d * 7f;
                float x = st[i * 4] * w, y = st[i * 4 + 1] * h;
                p.setColor(0xFFFFFFFF);
                p.setAlpha((int) (60 + 150 * al));
                star.reset();
                star.moveTo(x, y - rr);
                star.quadTo(x, y, x + rr, y);
                star.quadTo(x, y, x, y + rr);
                star.quadTo(x, y, x - rr, y);
                star.quadTo(x, y, x, y - rr);
                cv.drawPath(star, p);
            }
            for (int i = 0; i < PETALS; i++) {
                float y = ((pt[i * 6 + 1] + t * pt[i * 6 + 2]) % 1f) * (h + 40 * d) - 20 * d;
                float x = (pt[i * 6] + (float) Math.sin(t * 0.8f + pt[i * 6 + 4]) * pt[i * 6 + 3]) * w;
                float rot = (t * 40f + pt[i * 6 + 4] * 50f) % 360f;
                float sz = pt[i * 6 + 5] * d * 7f;
                cv.save();
                cv.translate(x, y);
                cv.rotate(rot);
                rf.set(-sz, -sz * 0.55f, sz, sz * 0.55f);
                p.setColor(0xFFFFC2E0);
                p.setAlpha(150);
                cv.drawOval(rf, p);
                cv.restore();
            }
            postInvalidateOnAnimation();
        }
    }
}
