package com.risemove.alarm;

import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.graphics.Color;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.format.DateFormat;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.NumberPicker;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import java.util.Arrays;
import org.json.JSONException;
import org.json.JSONObject;

public final class AlarmEditorActivity extends Screen {
    static final String COPY_FROM = "copy_from";
    private static final String[] DAYS = {"Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"};
    private String originalId;
    private boolean copying;
    private Alarm draft;
    private EditText name, custom;
    private TextView customCaption;
    private Button time, repeat;
    private Spinner type, sound;
    private NumberPicker goal;
    private Switch vibrate;
    private TextView unit;
    private Exercise selected;
    private Exercise[] options;
    private final int[] exerciseGoals = new int[Exercise.values().length];
    private MediaPlayer previewSound;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        originalId = getIntent().getStringExtra("id");
        String copyFrom = getIntent().getStringExtra(COPY_FROM);
        copying = originalId == null && copyFrom != null;
        if (state != null) {
            try {
                draft = Alarm.read(new JSONObject(state.getString("draft")));
            } catch (JSONException error) {
                throw new IllegalStateException(error);
            }
        } else {
            Alarm source = new AlarmStore(this).find(copying ? copyFrom : originalId);
            if (source == null && (copying || originalId != null)) {
                finish();
                return;
            }
            draft = source == null ? new Alarm() : copying ? source.copySettings() : source;
        }
        selected = Exercise.fromId(draft.activity);
        for (Exercise exercise : Exercise.values()) exerciseGoals[exercise.id] = exercise.defaultGoal();
        int[] savedGoals = state == null ? null : state.getIntArray("exerciseGoals");
        if (savedGoals != null) {
            System.arraycopy(savedGoals, 0, exerciseGoals, 0, Math.min(savedGoals.length, exerciseGoals.length));
        }
        exerciseGoals[selected.id] = draft.goal;
        render();
    }

    @Override protected boolean watchForRingingAlarm() { return true; }

    private void render() {
        layout();
        label("RISE & MOVE", 15, LIME, true);
        label(copying ? "Duplicate alarm" : originalId == null ? "New alarm" : "Edit alarm",
                40, Color.WHITE, true);
        panel();
        label("Schedule", 21, Color.WHITE, true);
        time = button(displayTime(draft.hour, draft.minute), false, () -> new TimePickerDialog(this, (view, h, m) -> {
            draft.hour = h;
            draft.minute = m;
            updateTimeLabel();
        }, draft.hour, draft.minute, DateFormat.is24HourFormat(this)).show());
        updateTimeLabel();
        name = field("Alarm label", draft.label);
        repeat = button("", false, this::pickDays);
        updateRepeatLabel();
        endPanel();

        panel();
        label("Exercise", 21, Color.WHITE, true);
        Exercise.Category[] categories = Exercise.Category.values();
        label("Category", 15, MUTED, false);
        Spinner category = spinner(Arrays.stream(categories).map(item -> item.label).toArray(String[]::new),
                selected.category.ordinal(), "Exercise category");
        label("Activity", 15, MUTED, false);
        type = new Spinner(this);
        type.setContentDescription("Exercise");
        add(type, 48);
        populateExercises();
        customCaption = label("Name your movement", 15, MUTED, false);
        custom = textField("Name your movement", draft.custom);
        unit = label("", 15, MUTED, false);
        goal = new NumberPicker(this);
        goal.setDescendantFocusability(NumberPicker.FOCUS_BLOCK_DESCENDANTS);
        add(goal, 108);
        configureGoal();
        type.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position < options.length && options[position] != selected) {
                    selected = options[position];
                    configureGoal();
                }
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
        category.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                Exercise.Category next = categories[position];
                if (next == selected.category) return;
                selected = next.exercises()[0];
                populateExercises();
                configureGoal();
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
        button("Test challenge", false, () -> {
            readFields();
            startActivity(ChallengeActivity.practiceIntent(this, draft));
        });
        endPanel();

        panel();
        label("Sound", 21, Color.WHITE, true);
        sound = spinner(AlarmSounds.NAMES, draft.sound, "Alarm sound");
        button("Preview sound", false, this::playPreview);
        vibrate = new Switch(this);
        vibrate.setText("Vibrate while ringing");
        vibrate.setChecked(draft.vibrate);
        add(vibrate, 48);
        endPanel();

        button(originalId == null ? "Save and turn on" : "Save alarm", true, this::save);
        if (originalId != null) button("Delete alarm", false, this::confirmDelete);
    }

    private EditText field(String title, String value) {
        label(title, 15, MUTED, false);
        return textField(title, value);
    }

    private EditText textField(String title, String value) {
        EditText field = new EditText(this);
        field.setSingleLine();
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(50)});
        field.setText(value);
        field.setContentDescription(title);
        add(field, 52);
        return field;
    }

    private Spinner spinner(String[] items, int selection, String title) {
        Spinner view = new Spinner(this);
        setOptions(view, items, selection);
        view.setContentDescription(title);
        add(view, 48);
        return view;
    }

    private void setOptions(Spinner view, String[] items, int selection) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, items);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        view.setAdapter(adapter);
        view.setSelection(selection);
    }

    private void populateExercises() {
        options = selected.category.exercises();
        int index = Arrays.asList(options).indexOf(selected);
        setOptions(type, Arrays.stream(options).map(item -> item.label).toArray(String[]::new), index);
    }

    private void configureGoal() {
        Exercise exercise = selected;
        int secondsPerUnit = exercise.mode == Exercise.Mode.BREATHING ? exercise.cycleSeconds() : 1;
        int low = exercise.isTimed() && exercise.mode != Exercise.Mode.BREATHING ? 5 : 1;
        int high = exercise.isTimed() ? 120 / secondsPerUnit : 30;
        custom.setVisibility(exercise == Exercise.CUSTOM_MOVEMENT ? View.VISIBLE : View.GONE);
        customCaption.setVisibility(custom.getVisibility());
        unit.setText(switch (exercise.mode) {
            case REPS -> "Repetitions";
            case MOVEMENT -> "Seconds of movement";
            case HOLD -> "Seconds in pose";
            case BREATHING -> "Breathing cycles · " + secondsPerUnit + " sec each";
        });
        goal.setOnValueChangedListener(null);
        goal.setMinValue(1);
        goal.setMaxValue(high);
        goal.setMinValue(low);
        goal.setValue(Math.max(low, Math.min(high, exerciseGoals[exercise.id] / secondsPerUnit)));
        goal.setOnValueChangedListener((picker, before, after) ->
                exerciseGoals[exercise.id] = after * secondsPerUnit);
    }

    private void pickDays() {
        boolean[] checked = new boolean[DAYS.length];
        for (int i = 0; i < checked.length; i++) checked[i] = (draft.days & (1 << i)) != 0;
        new AlertDialog.Builder(this).setTitle("Repeat days")
                .setMultiChoiceItems(DAYS, checked, (dialog, index, selected) -> checked[index] = selected)
                .setPositiveButton("Done", (dialog, which) -> {
                    draft.days = 0;
                    for (int i = 0; i < checked.length; i++) if (checked[i]) draft.days |= 1 << i;
                    updateRepeatLabel();
                }).setNeutralButton("One time", (dialog, which) -> {
                    draft.days = 0;
                    updateRepeatLabel();
                }).setNegativeButton("Cancel", null).show();
    }

    private void updateTimeLabel() {
        String value = displayTime(draft.hour, draft.minute);
        time.setText(value);
        time.setContentDescription("Alarm time, " + value);
    }

    private void updateRepeatLabel() {
        String value = MainActivity.repeatLabel(draft.days);
        repeat.setText(value);
        repeat.setContentDescription("Repeat days, " + value);
    }

    private void readFields() {
        draft.label = name.getText().toString().trim();
        draft.custom = custom.getText().toString().trim();
        draft.activity = selected.id;
        draft.goal = selected.mode == Exercise.Mode.BREATHING
                ? goal.getValue() * selected.cycleSeconds() : goal.getValue();
        exerciseGoals[selected.id] = draft.goal;
        draft.sound = sound.getSelectedItemPosition();
        draft.vibrate = vibrate.isChecked();
    }

    private void save() {
        readFields();
        AlarmStore store = new AlarmStore(this);
        Alarm prior = store.find(originalId);
        if (prior == null && originalId != null) {
            finish();
            return;
        }
        draft.next = draft.nextWhenSaved(prior, System.currentTimeMillis());
        if (draft.next != 0 && !readyToSchedule()) {
            startActivity(new Intent(this, SetupActivity.class));
            return;
        }
        if (prior != null) store.alarms.remove(prior);
        store.alarms.add(draft);
        if (saveSchedule(store, draft)) finish();
    }

    private void confirmDelete() {
        new AlertDialog.Builder(this).setTitle("Delete this alarm?")
                .setNegativeButton("Keep alarm", null)
                .setPositiveButton("Delete", (dialog, which) -> {
                    AlarmStore store = new AlarmStore(this);
                    Alarm alarm = store.find(originalId);
                    if (alarm == null) {
                        finish();
                        return;
                    }
                    store.alarms.remove(alarm);
                    alarm.next = 0;
                    if (saveSchedule(store, alarm)) finish();
                }).show();
    }

    private void playPreview() {
        stopPreview();
        previewSound = AlarmSounds.create(this, sound.getSelectedItemPosition());
        if (previewSound != null) {
            previewSound.setOnCompletionListener(player -> stopPreview());
            previewSound.start();
        }
    }

    private void stopPreview() {
        if (previewSound != null) previewSound.release();
        previewSound = null;
    }

    @Override protected void onPause() {
        stopPreview();
        super.onPause();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        if (draft == null) return;
        readFields();
        try {
            state.putString("draft", draft.json().toString());
        } catch (JSONException error) {
            throw new IllegalStateException(error);
        }
        state.putIntArray("exerciseGoals", exerciseGoals);
    }
}
