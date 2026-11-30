package com.risemove.alarm;

import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import androidx.activity.ComponentActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import android.text.format.DateFormat;
import java.util.Calendar;

abstract class Screen extends ComponentActivity {
    static final int INK = Color.rgb(18, 22, 19);
    static final int PANEL = Color.rgb(36, 45, 38);
    static final int LIME = Color.rgb(215, 255, 104);
    static final int MUTED = Color.rgb(183, 197, 185);
    LinearLayout body;
    private LinearLayout root;
    private SharedPreferences watched;
    private boolean openingChallenge;
    private final SharedPreferences.OnSharedPreferenceChangeListener listener = (prefs, key) -> {
        if (AlarmStore.STATE.equals(key)) getWindow().getDecorView().post(() -> {
            if (watched != null) openActiveChallenge();
        });
    };

    protected boolean watchForRingingAlarm() { return false; }

    @Override protected void onResume() {
        super.onResume();
        if (watchForRingingAlarm()) {
            openingChallenge = false;
            watched = new AlarmStore(this).prefs;
            watched.registerOnSharedPreferenceChangeListener(listener);
            openActiveChallenge();
        }
    }

    @Override protected void onPause() {
        if (watched != null) watched.unregisterOnSharedPreferenceChangeListener(listener);
        watched = null;
        super.onPause();
    }

    private void openActiveChallenge() {
        if (!openingChallenge && new AlarmStore(this).active() != null) {
            openingChallenge = true;
            startActivity(ChallengeActivity.liveIntent(this));
        }
    }

    void layout() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(INK);
        ViewCompat.setOnApplyWindowInsetsListener(scroll, (view, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            int keyboard = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
            view.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, keyboard));
            return insets;
        });
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(22), dp(24), dp(22), dp(24));
        root = body;
        scroll.addView(body);
        setContentView(scroll);
    }

    void panel() {
        LinearLayout section = new LinearLayout(this);
        section.setOrientation(LinearLayout.VERTICAL);
        section.setPadding(dp(16), dp(16), dp(16), dp(8));
        GradientDrawable background = new GradientDrawable();
        background.setColor(PANEL);
        background.setCornerRadius(dp(20));
        section.setBackground(background);
        add(section, -2);
        body = section;
    }

    void endPanel() { body = root; }

    String displayTime(int hour, int minute) {
        Calendar value = Calendar.getInstance();
        value.set(Calendar.HOUR_OF_DAY, hour);
        value.set(Calendar.MINUTE, minute);
        return DateFormat.getTimeFormat(this).format(value.getTime());
    }

    boolean readyToSchedule() {
        return AlarmScheduler.allowed(this) && AlarmAccess.notifications(this) && AlarmAccess.camera(this);
    }

    boolean saveSchedule(AlarmStore store, Alarm alarm) {
        AlarmStore before = new AlarmStore(this);
        try {
            AlarmScheduler.schedule(this, alarm);
            if (store.persist()) return true;
            AlarmScheduler.cancel(this, alarm.id);
            Alarm old = before.find(alarm.id);
            if (old != null) AlarmScheduler.schedule(this, old);
        } catch (SecurityException failure) {
            Toast.makeText(this, "Allow exact alarms in Settings and try again.", Toast.LENGTH_LONG).show();
            return false;
        }
        Toast.makeText(this, "Could not save the alarm. Try again.", Toast.LENGTH_LONG).show();
        return false;
    }

    int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    void add(View view, int height) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, height < 0 ? height : dp(height));
        params.bottomMargin = dp(10);
        body.addView(view, params);
    }

    TextView label(String value, int size, int color, boolean bold) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color);
        if (bold) text.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        add(text, -2);
        return text;
    }

    Button button(String title, boolean primary, Runnable action) {
        Button button = new Button(this);
        button.setText(title);
        button.setAllCaps(false);
        button.setTextColor(primary ? INK : Color.WHITE);
        GradientDrawable shape = new GradientDrawable();
        shape.setCornerRadius(dp(16));
        shape.setColor(primary ? LIME : (body == root ? PANEL : INK));
        button.setBackground(shape);
        button.setOnClickListener(view -> action.run());
        add(button, 50);
        return button;
    }
}
