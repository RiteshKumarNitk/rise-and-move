package com.risemove.alarm;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.PointF;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.media.AudioManager;
import android.view.View;
import android.view.WindowManager;
import android.widget.ProgressBar;
import android.widget.Button;
import android.widget.TextView;
import androidx.activity.OnBackPressedCallback;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.pose.Pose;
import com.google.mlkit.vision.pose.PoseDetection;
import com.google.mlkit.vision.pose.PoseDetector;
import com.google.mlkit.vision.pose.PoseLandmark;
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions;
import static com.google.mlkit.vision.pose.PoseLandmark.*;

public final class ChallengeActivity extends Screen {
    private static final String PRACTICE = "com.risemove.alarm.PRACTICE";
    private final RepCounter repetitions = new RepCounter();
    private final MotionCounter motion = new MotionCounter();
    private final PoseHoldTimer hold = new PoseHoldTimer();
    private boolean test, finished, starting, resumed, switchingToAlarm;
    private int goal, count, trackedSide = -1;
    private Exercise exercise;
    private Alarm alarm;
    private long occurrence;
    private PreviewView previewView;
    private TextView progress, hint, breathingCue;
    private Button camera;
    private ProgressBar bar;
    private ProcessCameraProvider provider;
    private PoseDetector detector;
    private Preview preview;
    private ImageAnalysis analysis;
    private int captureEpoch;

    static Intent liveIntent(Context context) {
        return new Intent(context, ChallengeActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
    }

    static Intent practiceIntent(Context context, Alarm alarm) {
        return new Intent(context, ChallengeActivity.class).setAction(PRACTICE)
                .putExtra("activity", alarm.activity).putExtra("goal", alarm.goal)
                .putExtra("custom", alarm.custom);
    }

    @Override protected boolean watchForRingingAlarm() { return test; }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        test = PRACTICE.equals(getIntent().getAction());
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(!test);
            setTurnScreenOn(!test);
        } else if (!test) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                    | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        }
        setVolumeControlStream(AudioManager.STREAM_ALARM);
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                if (test || finished) leave();
                else moveTaskToBack(true);
            }
        });
        if (state != null && state.getBoolean("finished")) {
            showCompletion(state.getString("completedName"), state.getInt("count"), state.getBoolean("timed"));
            return;
        }
        AlarmStore.Session active = test ? null : new AlarmStore(this).active();
        if (!test && active == null) {
            finish();
            return;
        }
        if (test) {
            alarm = new Alarm();
            alarm.activity = getIntent().getIntExtra("activity", 0);
            alarm.goal = getIntent().getIntExtra("goal", 5);
            alarm.custom = getIntent().getStringExtra("custom");
            count = state == null ? 0 : state.getInt("count");
        } else {
            alarm = active.alarm;
            occurrence = active.occurrence;
            count = active.count;
        }
        exercise = Exercise.fromId(alarm.activity);
        goal = alarm.goal;
        motion.reset(count);
        hold.reset(count);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        layout();
        label(test ? "PRACTICE" : "ALARM RINGING", 15, LIME, true);
        label(alarm.activityName(), 38, Color.WHITE, true);
        progress = label("", 36, Color.WHITE, true);
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(goal);
        add(bar, 10);
        label(exercise.instructions, 16, MUTED, false);
        if (exercise.mode == Exercise.Mode.BREATHING) {
            breathingCue = label("Timer paused", 26, LIME, true);
            label("The camera checks that you stay in view.", 15, MUTED, false);
        }
        previewView = new PreviewView(this);
        previewView.setImplementationMode(PreviewView.ImplementationMode.COMPATIBLE);
        previewView.setScaleType(PreviewView.ScaleType.FIT_CENTER);
        add(previewView, 260);
        hint = label("Enable the camera to begin.", 16, MUTED, false);
        camera = button("Enable camera", true, this::requestCamera);
        if (test) button("Exit practice", false, this::finish);
        updateProgress();
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        AlarmStore.Session active = new AlarmStore(this).active();
        if (!PRACTICE.equals(intent.getAction()) && active != null
                && (test || finished || alarm == null || !alarm.id.equals(active.alarm.id)
                || occurrence != active.occurrence)) {
            setIntent(intent);
            switchingToAlarm = true;
            recreate();
        }
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        if (finished || isFinishing()) return;
        if (!test) {
            AlarmStore.Session active = new AlarmStore(this).active();
            if (active == null || !active.alarm.id.equals(alarm.id) || occurrence != active.occurrence) {
                leave();
                return;
            }
            if (!RingService.running) RingService.start(this);
        }
        if (AlarmAccess.camera(this)) startCamera();
        else camera.setVisibility(View.VISIBLE);
    }

    private void requestCamera() {
        if (finished) return;
        if (AlarmAccess.camera(this)) {
            startCamera();
            return;
        }
        var prefs = new AlarmStore(this).prefs;
        if (!prefs.getBoolean("askedCamera", false)
                || shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)) {
            prefs.edit().putBoolean("askedCamera", true).apply();
            requestPermissions(new String[]{Manifest.permission.CAMERA}, 1);
        } else startActivity(AlarmAccess.appSettings(this));
    }

    @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(request, permissions, results);
        if (request != 1) return;
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) startCamera();
        else hint.setText("Allow camera access in Android Settings to use tracking.");
    }

    private void startCamera() {
        if (starting || detector != null) return;
        starting = true;
        var future = ProcessCameraProvider.getInstance(this);
        var main = ContextCompat.getMainExecutor(this);
        future.addListener(() -> {
            if (isDestroyed() || isFinishing() || finished) return;
            starting = false;
            try {
                provider = future.get();
                CameraSelector camera = provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
                        ? CameraSelector.DEFAULT_FRONT_CAMERA : CameraSelector.DEFAULT_BACK_CAMERA;
                detector = PoseDetection.getClient(new PoseDetectorOptions.Builder()
                        .setDetectorMode(PoseDetectorOptions.STREAM_MODE).build());
                preview = new Preview.Builder().build();
                preview.setSurfaceProvider(previewView.getSurfaceProvider());
                analysis = new ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build();
                analysis.setAnalyzer(main, this::analyze);
                provider.bindToLifecycle(this, camera, preview, analysis);
                hint.setText("Finding your pose…");
                this.camera.setVisibility(View.GONE);
            } catch (Exception failure) {
                releaseCamera();
                hint.setText("Camera unavailable. Check access and try again.");
                this.camera.setText("Retry camera");
                this.camera.setVisibility(View.VISIBLE);
            }
        }, main);
    }

    @androidx.annotation.OptIn(markerClass = androidx.camera.core.ExperimentalGetImage.class)
    private void analyze(ImageProxy frame) {
        var image = frame.getImage();
        if (!resumed || finished || detector == null || image == null) {
            frame.close();
            return;
        }
        int epoch = captureEpoch;
        long timestamp = SystemClock.elapsedRealtime();
        detector.process(InputImage.fromMediaImage(image, frame.getImageInfo().getRotationDegrees()))
                .addOnCompleteListener(task -> {
                    frame.close();
                    if (!resumed || finished || epoch != captureEpoch || isDestroyed() || isFinishing()) return;
                    if (task.isSuccessful()) measure(task.getResult(), timestamp);
                    else {
                        repetitions.reset();
                        motion.pause();
                        hold.pause();
                        setHint("Could not read the camera frame. Hold your position.");
                        updateBreathingCue(false);
                    }
                });
    }

    private void measure(Pose pose, long timestamp) {
        int previous = count;
        switch (exercise.mode) {
            case REPS -> {
                if (measureRep(pose)) count++;
            }
            case MOVEMENT -> measureMotion(pose, timestamp);
            case HOLD, BREATHING -> measureHold(pose, timestamp);
        }
        if (count == previous) return;
        count = Math.min(count, goal);
        if (!test && !new AlarmStore(this).advance(alarm.id, occurrence, count)) {
            count = previous;
            motion.reset(previous);
            hold.reset(previous);
            setHint("Could not save your progress. Continue to retry.");
            return;
        }
        updateProgress();
        if (count == goal) showCompletion(alarm.activityName(), count, exercise.isTimed());
    }

    private void measureMotion(Pose pose, long timestamp) {
        float[] upperBody = points(pose, LEFT_SHOULDER, RIGHT_SHOULDER, LEFT_WRIST, RIGHT_WRIST,
                LEFT_HIP, RIGHT_HIP);
        if (upperBody == null) {
            motion.pause();
            setHint("Keep your shoulders, hands and hips in view.");
            return;
        }
        double torso = Math.hypot((upperBody[0] + upperBody[2] - upperBody[8] - upperBody[10]) / 2,
                (upperBody[1] + upperBody[3] - upperBody[9] - upperBody[11]) / 2);
        if (torso < 18) {
            motion.pause();
            setHint("Move a little closer to the camera.");
            return;
        }
        motion.update(timestamp, upperBody, torso);
        count = motion.seconds();
        setHint("Keep moving. Pauses do not count.");
    }

    private boolean measureRep(Pose pose) {
        switch (exercise) {
            case JUMPING_JACKS -> {
                float[] body = points(pose, LEFT_SHOULDER, RIGHT_SHOULDER, LEFT_WRIST, RIGHT_WRIST,
                        LEFT_ANKLE, RIGHT_ANKLE);
                setHint(JumpingJacks.isInView(body) ? "Open, then return to the starting position."
                        : "Keep both shoulders, hands and feet in view.");
                return JumpingJacks.update(repetitions, body);
            }
            case ARM_RAISES -> {
                float[] body = points(pose, LEFT_SHOULDER, RIGHT_SHOULDER, LEFT_HIP, RIGHT_HIP,
                        LEFT_WRIST, RIGHT_WRIST);
                setHint(body == null ? "Keep both hands and your upper body in view."
                        : "Raise both arms out to the sides, then lower them.");
                return ExercisePose.armRaise(repetitions, body);
            }
            case MARCHING -> {
                float[] body = points(pose, LEFT_SHOULDER, RIGHT_SHOULDER, LEFT_HIP, RIGHT_HIP,
                        LEFT_KNEE, RIGHT_KNEE, LEFT_ANKLE, RIGHT_ANKLE);
                setHint(body == null ? "Keep your shoulders, knees and feet in view."
                        : "Lift a knee, then return your foot to the floor.");
                return ExercisePose.march(repetitions, body);
            }
            default -> {
                return measureSideRep(pose);
            }
        }
    }

    private boolean measureSideRep(Pose pose) {
        boolean pushUps = exercise == Exercise.PUSH_UPS;
        float[] left = pushUps ? points(pose, LEFT_SHOULDER, LEFT_ELBOW, LEFT_WRIST, LEFT_HIP)
                : points(pose, LEFT_HIP, LEFT_KNEE, LEFT_ANKLE, LEFT_SHOULDER);
        float[] right = pushUps ? points(pose, RIGHT_SHOULDER, RIGHT_ELBOW, RIGHT_WRIST, RIGHT_HIP)
                : points(pose, RIGHT_HIP, RIGHT_KNEE, RIGHT_ANKLE, RIGHT_SHOULDER);
        if (left == null && right == null) {
            repetitions.reset();
            setHint("Turn sideways and show the full movement.");
            return false;
        }
        int side = left != null && (trackedSide != 1 || right == null) ? 0 : 1;
        if (side != trackedSide) repetitions.reset();
        trackedSide = side;
        float[] joints = side == 0 ? left : right;
        boolean positioned = !pushUps || Math.abs(joints[0] - joints[6]) >= Math.abs(joints[1] - joints[7]);
        setHint(positioned ? "Lower, then straighten to count a rep."
                : "Show your side with your body in push-up position.");
        return repetitions.update(positioned ? ExercisePose.angle(joints, 0, 2, 4) : Double.NaN,
                pushUps ? 105 : 115, 155);
    }

    private void measureHold(Pose pose, long timestamp) {
        boolean valid = switch (exercise) {
            case MOUNTAIN -> ExercisePose.mountain(points(pose, LEFT_SHOULDER, RIGHT_SHOULDER,
                    LEFT_HIP, RIGHT_HIP, LEFT_KNEE, RIGHT_KNEE, LEFT_ANKLE, RIGHT_ANKLE, LEFT_WRIST, RIGHT_WRIST));
            case TREE -> ExercisePose.tree(points(pose, LEFT_SHOULDER, RIGHT_SHOULDER,
                    LEFT_HIP, RIGHT_HIP, LEFT_KNEE, RIGHT_KNEE, LEFT_ANKLE, RIGHT_ANKLE));
            case CHAIR -> ExercisePose.chair(points(pose, LEFT_SHOULDER, LEFT_WRIST, LEFT_HIP, LEFT_KNEE, LEFT_ANKLE))
                    || ExercisePose.chair(points(pose, RIGHT_SHOULDER, RIGHT_WRIST, RIGHT_HIP, RIGHT_KNEE, RIGHT_ANKLE));
            default -> ExercisePose.uprightTorso(points(pose, LEFT_SHOULDER, RIGHT_SHOULDER, LEFT_HIP, RIGHT_HIP)) > 0;
        };
        hold.update(timestamp, valid);
        count = hold.seconds();
        if (exercise.mode == Exercise.Mode.BREATHING) {
            updateBreathingCue(valid);
            setHint(valid ? "Stay comfortably in view." : "Keep your shoulders and hips in view to resume.");
        } else {
            setHint(valid ? "Hold the pose." : "Timer paused. Get into the pose and stay in view.");
        }
    }

    private void updateBreathingCue(boolean valid) {
        if (breathingCue == null) return;
        String text = "Timer paused";
        if (valid) {
            int phase = count % exercise.cycleSeconds();
            text = phase < exercise.inhaleSeconds
                    ? "Breathe in · " + (exercise.inhaleSeconds - phase) + " sec"
                    : "Breathe out · " + (exercise.cycleSeconds() - phase) + " sec";
        }
        if (!text.contentEquals(breathingCue.getText())) breathingCue.setText(text);
    }

    private void setHint(String text) {
        if (!text.contentEquals(hint.getText())) hint.setText(text);
    }

    private static float[] points(Pose pose, int... types) {
        float[] coordinates = new float[types.length * 2];
        for (int i = 0; i < types.length; i++) {
            PoseLandmark landmark = pose.getPoseLandmark(types[i]);
            if (landmark == null || landmark.getInFrameLikelihood() < .55f) return null;
            PointF point = landmark.getPosition();
            coordinates[i * 2] = point.x;
            coordinates[i * 2 + 1] = point.y;
        }
        return coordinates;
    }

    private void updateProgress() {
        progress.setText(count + " / " + goal + (exercise.isTimed() ? " sec" : " reps"));
        bar.setProgress(count);
    }

    private String completedName;
    private boolean completedTimed;

    private void showCompletion(String name, int finalCount, boolean timed) {
        finished = true;
        completedName = name;
        completedTimed = timed;
        count = finalCount;
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        releaseCamera();
        layout();
        label("RISE & MOVE", 15, LIME, true);
        label(test ? "Practice complete" : "Challenge complete", 40, Color.WHITE, true);
        label(name + " · " + finalCount + (timed ? " seconds" : " reps"), 20, MUTED, false);
        button(test ? "Back to editor" : "Back to alarms", true, this::leave);
    }

    private void leave() {
        if (!test) startActivity(new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
        finish();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt("count", count);
        state.putBoolean("finished", finished && !switchingToAlarm);
        state.putString("completedName", completedName);
        state.putBoolean("timed", completedTimed);
    }

    private void releaseCamera() {
        if (analysis != null) analysis.clearAnalyzer();
        if (provider != null && preview != null && analysis != null) provider.unbind(preview, analysis);
        preview = null;
        analysis = null;
        if (detector != null) detector.close();
        detector = null;
    }

    @Override protected void onPause() {
        resumed = false;
        captureEpoch++;
        repetitions.reset();
        motion.pause();
        hold.pause();
        updateBreathingCue(false);
        super.onPause();
    }

    @Override protected void onDestroy() {
        releaseCamera();
        super.onDestroy();
    }
}
