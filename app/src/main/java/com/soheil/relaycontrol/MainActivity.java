package com.soheil.relaycontrol;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.telephony.SmsManager;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;

public class MainActivity extends Activity {
    private final Handler handler = new Handler();
    private LinearLayout root, relayContainer;
    private TextView phoneView, cooldownView, temp1View, temp2View, memoryView, lastReplyView;
    private TextView[] stateViews = new TextView[4];
    private Button[] onButtons = new Button[4];
    private Button[] offButtons = new Button[4];
    private Button[] timerButtons = new Button[2];
    private Button memoryOnButton, memoryOffButton;
    private final ArrayList<Button> smsButtons = new ArrayList<>();
    private TemperatureChart chart1, chart2;
    private String phone = "";
    private String[] relayNames = {"رله ۱", "رله ۲", "رله ۳ (لحظه‌ای)", "رله ۴ (لحظه‌ای)"};
    private String[] tempNames = {"دمای سنسور ۱", "دمای سنسور ۲"};

    private final int bg = Color.rgb(7, 14, 29);
    private final int cardTop = Color.rgb(23, 38, 61);
    private final int cardBottom = Color.rgb(14, 26, 45);
    private final int cyan = Color.rgb(56, 190, 224);
    private final int red = Color.rgb(180, 59, 76);
    private final int green = Color.rgb(20, 153, 111);
    private final int muted = 0xff9aacc5;

    private final Runnable ticker = new Runnable() {
        @Override public void run() { refreshAll(); handler.postDelayed(this, 500); }
    };
    private final BroadcastReceiver replyReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) { refreshAll(); }
    };

    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + .5f); }

    private GradientDrawable shape(int top, int bottom, int stroke) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{top, bottom});
        d.setCornerRadius(dp(20));
        if (stroke != 0) d.setStroke(dp(1), stroke);
        return d;
    }

    private TextView text(String value, int size, int color) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        t.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL); t.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        return t;
    }

    private Button button(String value, int color) {
        Button b = new Button(this); b.setText(value); b.setTextColor(Color.WHITE); b.setTextSize(13);
        b.setAllCaps(false); b.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        b.setBackground(shape(color, darker(color), 0)); b.setPadding(dp(8), 0, dp(8), 0);
        b.setMinHeight(dp(44)); b.setStateListAnimator(null);
        return b;
    }

    private int darker(int color) {
        return Color.rgb((int)(Color.red(color)*.72f), (int)(Color.green(color)*.72f), (int)(Color.blue(color)*.72f));
    }

    private LinearLayout vertical() {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL);
        l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL); return l;
    }

    private LinearLayout horizontal() {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL); l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL); return l;
    }

    private void addGap(LinearLayout parent, int height) {
        View v = new View(this); parent.addView(v, new LinearLayout.LayoutParams(1, dp(height)));
    }

    private LinearLayout card() {
        LinearLayout c = vertical(); c.setPadding(dp(16), dp(15), dp(16), dp(15));
        c.setBackground(shape(cardTop, cardBottom, 0xff263c5a));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.bottomMargin = dp(12);
        root.addView(c, lp); return c;
    }

    private void addSectionTitle(String title, String sub) {
        LinearLayout row = vertical();
        TextView h = text(title, 18, Color.WHITE); h.setTypeface(Typeface.DEFAULT, Typeface.BOLD); row.addView(h);
        if (sub != null) { TextView s = text(sub, 11, muted); s.setPadding(0, dp(3), 0, 0); row.addView(s); }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = dp(12); lp.bottomMargin = dp(9);
        root.addView(row, lp);
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(bg); getWindow().setNavigationBarColor(bg);
        if (Build.VERSION.SDK_INT >= 29) getWindow().getDecorView().setSystemUiVisibility(0);
        loadSettings();
        ScrollView scroll = new ScrollView(this); scroll.setFillViewport(true);
        root = vertical(); root.setPadding(dp(16), dp(16), dp(16), dp(26)); root.setBackgroundColor(bg);
        scroll.addView(root); setContentView(scroll);
        buildScreen(); requestSmsPermissions(); AppState.restoreTimers(this); handler.post(ticker);
    }

    private void loadSettings() {
        SharedPreferences p = AppState.prefs(this); phone = p.getString("phone", "");
        for (int i = 0; i < 4; i++) relayNames[i] = p.getString("relay_name_" + i, relayNames[i]);
        for (int i = 0; i < 2; i++) tempNames[i] = p.getString("temp_name_" + i, tempNames[i]);
    }

    private void buildScreen() {
        LinearLayout hero = vertical(); hero.setPadding(dp(18), dp(19), dp(18), dp(18));
        hero.setBackground(shape(0xff183c5b, 0xff10243d, 0xff2e6687));
        LinearLayout.LayoutParams heroLp = new LinearLayout.LayoutParams(-1, -2); heroLp.bottomMargin = dp(13); root.addView(hero, heroLp);
        TextView eyebrow = text("SMART RELAY CONTROL", 10, 0xff8adcf0); eyebrow.setLetterSpacing(.16f); hero.addView(eyebrow);
        TextView title = text("مرکز کنترل هوشمند", 24, Color.WHITE); title.setTypeface(Typeface.DEFAULT, Typeface.BOLD); title.setPadding(0, dp(5), 0, dp(2)); hero.addView(title);
        TextView subtitle = text("مدیریت رله‌ها، پایش دما و زمان‌بندی دقیق", 12, 0xffc2d5e8); hero.addView(subtitle);
        addGap(hero, 13);
        LinearLayout heroStatus = horizontal();
        TextView dot = text("●", 14, 0xff54d6a5); dot.setGravity(Gravity.CENTER); heroStatus.addView(dot, new LinearLayout.LayoutParams(dp(24), dp(24)));
        TextView statusText = text("ارتباط از طریق پیامک", 12, 0xffd9e8f5); heroStatus.addView(statusText);
        hero.addView(heroStatus);

        LinearLayout device = card();
        LinearLayout deviceTop = horizontal();
        TextView deviceTitle = text("اتصال به دستگاه", 16, Color.WHITE); deviceTitle.setTypeface(null, Typeface.BOLD);
        deviceTop.addView(deviceTitle, new LinearLayout.LayoutParams(0, -2, 1));
        Button phoneButton = button("ویرایش شماره", 0xff315577); deviceTop.addView(phoneButton, new LinearLayout.LayoutParams(-2, dp(40)));
        device.addView(deviceTop); phoneButton.setOnClickListener(v -> editPhone());
        phoneView = text("", 13, 0xffd3e2f1); phoneView.setPadding(0, dp(9), 0, 0); device.addView(phoneView);
        Button savePhoneToBoard = button("✓   ثبت شماره در حافظه برد", 0xff0e8194);
        LinearLayout.LayoutParams savePhoneLp = new LinearLayout.LayoutParams(-1, dp(43)); savePhoneLp.topMargin = dp(10);
        device.addView(savePhoneToBoard, savePhoneLp); registerSmsButton(savePhoneToBoard);
        savePhoneToBoard.setOnClickListener(v -> sendSms("#RSFN"));
        cooldownView = text("", 12, 0xff8de0b7); cooldownView.setPadding(0, dp(7), 0, 0); device.addView(cooldownView);

        addSectionTitle("کنترل گروهی", "فرمان هم‌زمان برای رله‌های ۱ و ۲");
        LinearLayout group = card(); LinearLayout groupRow = horizontal();
        Button allOn = button("روشن کردن هر دو", green), allOff = button("خاموش کردن هر دو", red);
        groupRow.addView(allOn, new LinearLayout.LayoutParams(0, dp(48), 1));
        View spacer = new View(this); groupRow.addView(spacer, new LinearLayout.LayoutParams(dp(9), 1));
        groupRow.addView(allOff, new LinearLayout.LayoutParams(0, dp(48), 1)); group.addView(groupRow);
        registerSmsButton(allOn); registerSmsButton(allOff);
        allOn.setOnClickListener(v -> sendSms("#RAON")); allOff.setOnClickListener(v -> sendSms("#RAOF"));

        addSectionTitle("خروجی‌های دستگاه", "وضعیت فقط پس از دریافت پیام تأیید برد به‌روزرسانی می‌شود");
        relayContainer = vertical(); root.addView(relayContainer); buildRelayCards();

        addSectionTitle("پایش دما", "به‌روزرسانی کاملاً دستی؛ آخرین ۲۰ نمونه در نمودار ذخیره می‌شود");
        LinearLayout temps = card();
        temp1View = text("", 19, Color.WHITE); temp1View.setTypeface(null, Typeface.BOLD); temps.addView(temp1View);
        chart1 = new TemperatureChart(this, 1); LinearLayout.LayoutParams chartLp = new LinearLayout.LayoutParams(-1, dp(112)); chartLp.topMargin = dp(7); temps.addView(chart1, chartLp);
        View divider = new View(this); divider.setBackgroundColor(0xff2a3e59); LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(-1, dp(1)); divLp.topMargin = dp(12); divLp.bottomMargin = dp(12); temps.addView(divider, divLp);
        temp2View = text("", 19, Color.WHITE); temp2View.setTypeface(null, Typeface.BOLD); temps.addView(temp2View);
        chart2 = new TemperatureChart(this, 2); LinearLayout.LayoutParams chart2Lp = new LinearLayout.LayoutParams(-1, dp(112)); chart2Lp.topMargin = dp(7); temps.addView(chart2, chart2Lp);
        Button status = button("↻   دریافت آخرین وضعیت و دماها", 0xff167aa4);
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(-1, dp(50)); statusLp.topMargin = dp(14); temps.addView(status, statusLp);
        registerSmsButton(status); status.setOnClickListener(v -> sendSms("#RAVZ"));

        addSectionTitle("حافظه دستگاه", "وضعیت حافظه پس از پاسخ برد نمایش داده می‌شود");
        LinearLayout memory = card(); memoryView = text("وضعیت حافظه: نامشخص", 14, 0xffdce9f5); memory.addView(memoryView);
        LinearLayout memoryRow = horizontal(); memoryRow.setPadding(0, dp(10), 0, 0);
        memoryOnButton = button("فعال‌سازی حافظه", red); memoryOffButton = button("غیرفعال‌سازی حافظه", red);
        memoryRow.addView(memoryOnButton, new LinearLayout.LayoutParams(0, dp(46), 1));
        View gap = new View(this); memoryRow.addView(gap, new LinearLayout.LayoutParams(dp(8), 1));
        memoryRow.addView(memoryOffButton, new LinearLayout.LayoutParams(0, dp(46), 1)); memory.addView(memoryRow);
        registerSmsButton(memoryOnButton); registerSmsButton(memoryOffButton);
        memoryOnButton.setOnClickListener(v -> sendSms("#RAMO")); memoryOffButton.setOnClickListener(v -> sendSms("#RAMF"));

        addSectionTitle("تنظیمات", "شخصی‌سازی نام خروجی‌ها و سنسورها");
        LinearLayout settings = card();
        Button names = button("✎   ویرایش نام رله‌ها و سنسورها", 0xff315577);
        settings.addView(names, new LinearLayout.LayoutParams(-1, dp(48))); names.setOnClickListener(v -> editNames());

        addSectionTitle("آخرین پیام دریافتی", null);
        LinearLayout last = card(); lastReplyView = text("هنوز پاسخی از برد دریافت نشده است", 12, 0xffb7c8dc); lastReplyView.setGravity(Gravity.RIGHT); last.addView(lastReplyView);
        TextView foot = text("Relay Control  •  نسخه ۱.۱", 10, 0xff60758f); foot.setGravity(Gravity.CENTER); foot.setPadding(0, dp(7), 0, 0); root.addView(foot);
    }

    private void registerSmsButton(Button b) { smsButtons.add(b); }

    private void buildRelayCards() {
        relayContainer.removeAllViews();
        for (int i = 0; i < 4; i++) {
            final int index = i;
            LinearLayout c = vertical(); c.setPadding(dp(15), dp(14), dp(15), dp(14));
            c.setBackground(shape(cardTop, cardBottom, 0xff263c5a));
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2); cp.bottomMargin = dp(11); relayContainer.addView(c, cp);
            LinearLayout heading = horizontal();
            TextView number = text(String.format(java.util.Locale.US, "%02d", i + 1), 12, cyan);
            number.setGravity(Gravity.CENTER); number.setBackground(shape(0xff183e59, 0xff142e49, 0));
            heading.addView(number, new LinearLayout.LayoutParams(dp(38), dp(34)));
            TextView name = text(relayNames[i], 16, Color.WHITE); name.setTypeface(null, Typeface.BOLD); name.setPadding(dp(10), 0, 0, 0);
            heading.addView(name, new LinearLayout.LayoutParams(0, -2, 1)); c.addView(heading);
            stateViews[i] = text(i < 2 ? "وضعیت: نامشخص" : "خروجی لحظه‌ای • پالس ۱ ثانیه", 11, muted);
            stateViews[i].setPadding(0, dp(7), 0, dp(9)); c.addView(stateViews[i]);
            LinearLayout controls = horizontal(); c.addView(controls);
            if (i < 2) {
                onButtons[i] = button("روشن", red); offButtons[i] = button("خاموش", red);
                controls.addView(onButtons[i], new LinearLayout.LayoutParams(0, dp(45), 1));
                View g = new View(this); controls.addView(g, new LinearLayout.LayoutParams(dp(8), 1));
                controls.addView(offButtons[i], new LinearLayout.LayoutParams(0, dp(45), 1));
                onButtons[i].setOnClickListener(v -> sendSms(AppState.commandForRelay(index + 1, true)));
                offButtons[i].setOnClickListener(v -> sendSms(AppState.commandForRelay(index + 1, false)));
                registerSmsButton(onButtons[i]); registerSmsButton(offButtons[i]);
                timerButtons[i] = button("◷   تنظیم تایمر خاموشی", 0xff344f70);
                LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, dp(40)); tp.topMargin = dp(8); c.addView(timerButtons[i], tp);
                timerButtons[i].setOnClickListener(v -> editTimer(index + 1));
            } else {
                onButtons[i] = button("ارسال پالس یک‌ثانیه‌ای", 0xff167aa4);
                controls.addView(onButtons[i], new LinearLayout.LayoutParams(-1, dp(46)));
                onButtons[i].setOnClickListener(v -> sendSms(AppState.commandForRelay(index + 1, true)));
                registerSmsButton(onButtons[i]);
            }
        }
    }

    private void editPhone() {
        EditText input = new EditText(this); input.setSingleLine(true); input.setInputType(InputType.TYPE_CLASS_PHONE); input.setText(phone);
        new AlertDialog.Builder(this).setTitle("شماره سیم‌کارت دستگاه").setView(input)
                .setPositiveButton("ذخیره", (d, w) -> {
                    phone = input.getText().toString().trim(); AppState.prefs(this).edit().putString("phone", phone).apply(); refreshAll();
                }).setNegativeButton("انصراف", null).show();
    }

    private void editNames() {
        LinearLayout box = vertical(); box.setPadding(dp(16), dp(8), dp(16), dp(8));
        EditText[] fields = new EditText[6];
        for (int i = 0; i < 6; i++) {
            fields[i] = new EditText(this); fields[i].setSingleLine(true); fields[i].setTextSize(14);
            fields[i].setHint(i < 4 ? "نام رله " + (i + 1) : "نام سنسور " + (i - 3));
            fields[i].setText(i < 4 ? relayNames[i] : tempNames[i - 4]); box.addView(fields[i]);
        }
        new AlertDialog.Builder(this).setTitle("نام‌گذاری خروجی‌ها و سنسورها").setView(box)
                .setPositiveButton("ذخیره", (d, w) -> {
                    SharedPreferences.Editor e = AppState.prefs(this).edit();
                    for (int i = 0; i < 6; i++) {
                        String value = fields[i].getText().toString().trim(); if (value.isEmpty()) continue;
                        if (i < 4) { relayNames[i] = value; e.putString("relay_name_" + i, value); }
                        else { tempNames[i - 4] = value; e.putString("temp_name_" + (i - 4), value); }
                    }
                    e.apply(); rebuildNamesAndRefresh();
                }).setNegativeButton("انصراف", null).show();
    }

    private void rebuildNamesAndRefresh() { buildRelayCards(); refreshAll(); }

    private void editTimer(int relay) {
        EditText hours = new EditText(this); hours.setInputType(InputType.TYPE_CLASS_NUMBER); hours.setHint("ساعت");
        EditText minutes = new EditText(this); minutes.setInputType(InputType.TYPE_CLASS_NUMBER); minutes.setHint("دقیقه");
        LinearLayout box = vertical(); box.setPadding(dp(16), dp(8), dp(16), dp(8)); box.addView(hours); box.addView(minutes);
        long old = AppState.prefs(this).getLong("timer_duration_" + relay, 0L);
        if (old > 0) { hours.setText(Long.toString(old / 3600000L)); minutes.setText(Long.toString((old / 60000L) % 60)); }
        new AlertDialog.Builder(this).setTitle("تایمر " + relayNames[relay - 1] + " • از ۱ دقیقه تا ۴۸ ساعت").setView(box)
                .setPositiveButton("ذخیره", (d, w) -> {
                    try {
                        long h = hours.getText().toString().isEmpty() ? 0 : Long.parseLong(hours.getText().toString());
                        long m = minutes.getText().toString().isEmpty() ? 0 : Long.parseLong(minutes.getText().toString());
                        long duration = h * 3600000L + m * 60000L;
                        if (duration < 60000L || duration > 172800000L) {
                            Toast.makeText(this, "زمان باید بین ۱ دقیقه تا ۴۸ ساعت باشد", Toast.LENGTH_LONG).show(); return;
                        }
                        AppState.prefs(this).edit().putLong("timer_duration_" + relay, duration).apply();
                        Toast.makeText(this, "زمان ذخیره شد؛ با تأیید روشن‌شدن رله شروع می‌شود", Toast.LENGTH_LONG).show();
                    } catch (Exception ex) { Toast.makeText(this, "زمان واردشده معتبر نیست", Toast.LENGTH_SHORT).show(); }
                }).setNegativeButton("انصراف", null).show();
    }

    private void sendSms(String command) {
        if (command == null) return;
        long now = System.currentTimeMillis(); SharedPreferences p = AppState.prefs(this);
        long lockedUntil = p.getLong("lock_until", 0L);
        if (now < lockedUntil) { Toast.makeText(this, "تا پایان محدودیت ۳۰ ثانیه صبر کنید", Toast.LENGTH_SHORT).show(); refreshAll(); return; }
        if (phone.trim().isEmpty()) { Toast.makeText(this, "ابتدا شماره دستگاه را تنظیم کنید", Toast.LENGTH_LONG).show(); editPhone(); return; }
        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
            requestSmsPermissions(); Toast.makeText(this, "مجوز ارسال پیامک لازم است", Toast.LENGTH_LONG).show(); return;
        }
        try {
            SmsManager.getDefault().sendTextMessage(phone, null, command, null, null);
            p.edit().putLong("lock_until", now + AppState.COOLDOWN_MS).apply(); refreshAll();
            Toast.makeText(this, "فرمان ارسال شد؛ منتظر تأیید برد باشید", Toast.LENGTH_SHORT).show();
        } catch (Exception ex) { Toast.makeText(this, "ارسال پیامک ناموفق بود: " + ex.getMessage(), Toast.LENGTH_LONG).show(); }
    }

    private void requestSmsPermissions() {
        if (Build.VERSION.SDK_INT < 23) return;
        ArrayList<String> missing = new ArrayList<>();
        String[] permissions = {Manifest.permission.SEND_SMS, Manifest.permission.RECEIVE_SMS};
        for (String p : permissions) if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) missing.add(p);
        if (!missing.isEmpty()) requestPermissions(missing.toArray(new String[0]), 100);
    }

    private void refreshAll() {
        if (phoneView == null) return;
        SharedPreferences p = AppState.prefs(this); phone = p.getString("phone", "");
        phoneView.setText("شماره دستگاه: " + (phone.isEmpty() ? "هنوز ثبت نشده" : phone));
        long left = p.getLong("lock_until", 0L) - System.currentTimeMillis();
        boolean locked = left > 0;
        cooldownView.setText(locked ? "●  فرمان‌ها تا " + ((left + 999) / 1000) + " ثانیه دیگر قفل هستند" : "●  آماده دریافت فرمان جدید");
        cooldownView.setTextColor(locked ? 0xffffc477 : 0xff83e2b5);
        for (Button b : smsButtons) { b.setEnabled(!locked); b.setAlpha(locked ? .42f : 1f); }
        for (int i = 0; i < 2; i++) {
            int state = p.getInt("relay_state_" + (i + 1), -1);
            stateViews[i].setText(state == 1 ? "●  وضعیت تأییدشده: روشن" : state == 0 ? "●  وضعیت تأییدشده: خاموش" : "●  وضعیت: هنوز از برد دریافت نشده");
            stateViews[i].setTextColor(state == 1 ? 0xff83e2b5 : state == 0 ? 0xffff9ba7 : muted);
            onButtons[i].setBackground(shape(state == 1 ? green : red, darker(state == 1 ? green : red), 0));
            offButtons[i].setBackground(shape(state == 0 ? green : red, darker(state == 0 ? green : red), 0));
            long end = p.getLong("timer_end_" + (i + 1), 0L);
            if (end > 0) {
                long remain = Math.max(0, end - System.currentTimeMillis());
                timerButtons[i].setText("◷  زمان باقی‌مانده: " + formatTime(remain));
            } else timerButtons[i].setText("◷   تنظیم تایمر خاموشی");
        }
        temp1View.setText(tempNames[0] + "     " + p.getString("temp_1", "--") + " °C");
        temp2View.setText(tempNames[1] + "     " + p.getString("temp_2", "--") + " °C");
        String memoryState = p.getString("memory_state", "نامشخص");
        memoryView.setText("وضعیت حافظه: " + memoryState);
        memoryOnButton.setBackground(shape("فعال".equals(memoryState) ? green : red, darker("فعال".equals(memoryState) ? green : red), 0));
        memoryOffButton.setBackground(shape("غیرفعال".equals(memoryState) ? green : red, darker("غیرفعال".equals(memoryState) ? green : red), 0));
        lastReplyView.setText(p.getString("last_sms", "هنوز پاسخی از برد دریافت نشده است"));
        if (chart1 != null) chart1.invalidate(); if (chart2 != null) chart2.invalidate();
    }

    private String formatTime(long ms) {
        long total = (ms + 999) / 1000; long h = total / 3600, m = (total % 3600) / 60, s = total % 60;
        return h > 0 ? String.format(java.util.Locale.US, "%02d:%02d:%02d", h, m, s) : String.format(java.util.Locale.US, "%02d:%02d", m, s);
    }

    @Override protected void onResume() {
        super.onResume(); IntentFilter filter = new IntentFilter("com.soheil.relaycontrol.SMS_UPDATED");
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(replyReceiver, filter, Context.RECEIVER_NOT_EXPORTED); else registerReceiver(replyReceiver, filter);
        loadSettings(); refreshAll();
    }
    @Override protected void onPause() { try { unregisterReceiver(replyReceiver); } catch (Exception ignored) {} super.onPause(); }
    @Override protected void onDestroy() { handler.removeCallbacks(ticker); super.onDestroy(); }

    private class TemperatureChart extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG); private final int sensor;
        TemperatureChart(Context context, int which) { super(context); sensor = which; setLayerType(View.LAYER_TYPE_SOFTWARE, null); }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas); float w = getWidth(), h = getHeight();
            paint.setColor(0xff293d58); paint.setStrokeWidth(dp(1));
            for (int i = 1; i < 4; i++) canvas.drawLine(0, h * i / 4f, w, h * i / 4f, paint);
            String history = AppState.prefs(getContext()).getString("history_" + sensor, "");
            String[] values = history.isEmpty() ? new String[0] : history.split(","); ArrayList<Float> nums = new ArrayList<>();
            for (String value : values) try { nums.add(Float.parseFloat(value)); } catch (Exception ignored) {}
            if (nums.size() < 2) {
                paint.setColor(0xff8295ae); paint.setTextSize(dp(11)); canvas.drawText("برای نمایش نمودار، چند بار وضعیت دما را دریافت کنید", dp(5), h / 2f, paint); return;
            }
            float min = nums.get(0), max = nums.get(0); for (float v : nums) { min = Math.min(min, v); max = Math.max(max, v); }
            if (max - min < .1f) { max += 1f; min -= 1f; }
            paint.setColor(sensor == 1 ? 0xff48d2bb : 0xffffbd68); paint.setStrokeWidth(dp(2.6f)); paint.setStrokeCap(Paint.Cap.ROUND);
            for (int i = 0; i < nums.size() - 1; i++) {
                float x1 = w * i / (nums.size() - 1f), x2 = w * (i + 1) / (nums.size() - 1f);
                float y1 = h - dp(9) - (nums.get(i) - min) / (max - min) * (h - dp(18));
                float y2 = h - dp(9) - (nums.get(i + 1) - min) / (max - min) * (h - dp(18));
                canvas.drawLine(x1, y1, x2, y2, paint);
            }
        }
    }
}
