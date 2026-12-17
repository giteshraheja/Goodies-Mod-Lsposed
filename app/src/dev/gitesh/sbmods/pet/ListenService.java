package dev.gitesh.sbmods.pet;

import dev.gitesh.sbmods.R;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import java.util.ArrayList;
import java.util.Locale;

/** A few seconds of listening for a spoken answer (foreground service, microphone type; allowed while the pet is on screen). */
public class ListenService extends Service {
    static Ev target;
    private SpeechRecognizer sr;
    private final Handler h = new Handler(Looper.getMainLooper());

    static void start(Context c, Ev e) {
        if (c.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return;
        if (!SpeechRecognizer.isRecognitionAvailable(c)) return;
        target = e;
        try { c.startForegroundService(new Intent(c, ListenService.class)); } catch (Throwable ignored) {}
    }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm.getNotificationChannel("voice") == null)
            nm.createNotificationChannel(new NotificationChannel("voice", "Listening for a spoken answer", NotificationManager.IMPORTANCE_LOW));
        Notification n = new Notification.Builder(this, "voice").setSmallIcon(R.drawable.pet_ball)
            .setContentTitle("Listening for your answer…").setOngoing(true).build();
        try { startForeground(77, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE); }
        catch (Throwable t) { stopSelf(); return START_NOT_STICKY; }
        listen();
        h.postDelayed(this::finish, 9000);
        return START_NOT_STICKY;
    }

    private void listen() {
        try {
            sr = SpeechRecognizer.createSpeechRecognizer(this);
            sr.setRecognitionListener(new RecognitionListener() {
                @Override public void onResults(Bundle b) { handle(b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)); finish(); }
                @Override public void onError(int error) { finish(); }
                @Override public void onReadyForSpeech(Bundle b) {}
                @Override public void onBeginningOfSpeech() {}
                @Override public void onRmsChanged(float v) {}
                @Override public void onBufferReceived(byte[] b) {}
                @Override public void onEndOfSpeech() {}
                @Override public void onPartialResults(Bundle b) {}
                @Override public void onEvent(int t, Bundle b) {}
            });
            Intent ri = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag());
            sr.startListening(ri);
        } catch (Throwable t) { finish(); }
    }

    /** "yes" / "no" / "always", or an option number / words of its label. */
    private void handle(ArrayList<String> heard) {
        Ev e = target;
        if (e == null || e.ask == null || heard == null) return;
        for (String raw : heard) {
            String s = " " + raw.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9 ]", " ") + " ";
            if (e.isQuestion()) {
                String[] num = {"one|1|first", "two|2|second|to|too", "three|3|third", "four|4|fourth|for"};
                for (int k = 0; k < Math.min(4, e.options.length); k++) {
                    boolean hit = s.matches(".* (" + num[k] + ") .*");
                    String lbl = e.options[k].toLowerCase(Locale.ROOT).replaceAll("\\(.*?\\)", "").replaceAll("[^a-z0-9 ]", " ").trim();
                    if (hit || (lbl.length() > 2 && s.contains(" " + lbl + " "))) {
                        Answer.send(this, e.ask, "pick", e.options[k]);
                        Voice.confirm(this, "Got it: " + e.options[k]);
                        return;
                    }
                }
            } else {
                String ans = s.matches(".* (always) .*") && e.always ? "always"
                    : s.matches(".* (yes|yeah|yep|allow|okay|ok|sure|go ahead) .*") ? "allow"
                    : s.matches(".* (no|nope|deny|don t|stop|cancel) .*") ? "deny" : null;
                if (ans != null) {
                    Answer.send(this, e.ask, ans);
                    Voice.confirm(this, "allow".equals(ans) ? "Okay, allowed." : "always".equals(ans) ? "Okay, always allowed." : "Okay, denied.");
                    return;
                }
            }
        }
    }

    private void finish() {
        h.removeCallbacksAndMessages(null);
        if (sr != null) { try { sr.destroy(); } catch (Throwable ignored) {} sr = null; }
        target = null;
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    @Override public IBinder onBind(Intent i) { return null; }
}
