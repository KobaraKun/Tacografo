package es.tacografo.descansos;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;

/** La alarma mientras suena. Termina al cumplirse la duracion elegida o cuando Alerts la para. */
public class Ring extends Service {
    static final AudioAttributes ALARM = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
    static final long[] PATTERN = {0, 600, 250, 600, 250, 900, 400, 900, 1000};
    /** Tope de "hasta que la pare", por si el movil se queda solo. */
    private static final int MAX = 30 * 60;
    static volatile boolean on;

    private final Handler h = new Handler(Looper.getMainLooper());
    private MediaPlayer player;
    private AudioFocusRequest focus;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        if (i == null) { stopSelf(); return START_NOT_STICKY; }
        String t = i.getStringExtra("t"), x = i.getStringExtra("x");
        int left = i.getIntExtra("n", 0);
        startForeground(Alerts.ID_RING, Alerts.ringing(this, t, x, left, true, false, i.getBooleanExtra("s", false)));
        silence();
        on = true;
        // En el reloj el sistema puede dejar el aviso en una notificacion: la pantalla se abre desde aqui, si tiene el permiso.
        if (watch(this)) try {
            startActivity(new Intent(this, RingActivity.class).putExtra("t", t).putExtra("x", x).putExtra("n", left)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
        } catch (RuntimeException ignored) { }
        int secs = Settings.seconds(this);
        play();
        getSystemService(Vibrator.class).vibrate(VibrationEffect.createWaveform(PATTERN, 0), ALARM);
        h.postDelayed(() -> {
            // Nadie la ha parado: se queda la notificacion y, si quedan, se repite mas tarde.
            stopForeground(STOP_FOREGROUND_REMOVE);
            Alerts.unanswered(this, t, x, left);
            stopSelf();
        }, (secs == 0 ? MAX : secs) * 1000L);
        return START_NOT_STICKY;
    }

    /** El reloj solo vibra; el que suena es el movil. */
    static boolean watch(Context c) { return c.getPackageManager().hasSystemFeature(android.content.pm.PackageManager.FEATURE_WATCH); }

    private void play() {
        if (watch(this)) return;
        AudioManager am = getSystemService(AudioManager.class);
        if (am.getMode() != AudioManager.MODE_NORMAL) return; // en una llamada, solo vibra
        try { player = MediaPlayer.create(getApplicationContext(), R.raw.aviso, ALARM, am.generateAudioSessionId()); }
        catch (RuntimeException e) { player = null; }
        if (player == null) return;
        focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(ALARM).build();
        am.requestAudioFocus(focus);
        player.setLooping(true);
        player.start();
        Alerts.note(this, "sono", am.getStreamVolume(AudioManager.STREAM_ALARM) > 0 ? 1 : 0);
    }

    private void silence() {
        h.removeCallbacksAndMessages(null);
        if (player != null) { player.release(); player = null; }
        if (focus != null) { getSystemService(AudioManager.class).abandonAudioFocusRequest(focus); focus = null; }
        getSystemService(Vibrator.class).cancel();
    }

    @Override public void onDestroy() { on = false; silence(); super.onDestroy(); }

    /** Como suena la alarma, elegido por el usuario. */
    static final class Settings {
        static final int[] SECONDS = {5, 10, 15, 30, 60, 0}, MINUTES = {0, 1, 3, 5, 10, 15, 30}, TIMES = {1, 2, 3, 5, 10, 0};

        private static int get(Context c, String k, int def) { return c.getSharedPreferences("alarma", MODE_PRIVATE).getInt(k, def); }
        static void set(Context c, String k, int v) { c.getSharedPreferences("alarma", MODE_PRIVATE).edit().putInt(k, v).commit(); Sync.settings(c); }
        /** 0 = hasta que la pare. */
        static int seconds(Context c) { return get(c, "segundos", 15); }
        /** 0 = no repetir. */
        static int every(Context c) { return get(c, "cada", 5); }
        /** Repeticiones despues de la primera vez; -1 = sin limite. */
        static int repeats(Context c) { return every(c) == 0 ? 0 : get(c, "veces", 3) == 0 ? -1 : get(c, "veces", 3); }

        static String seconds(int s) { return s == 0 ? "Hasta que la pare" : s == 60 ? "1 minuto" : s + " segundos"; }
        static String every(int m) { return m == 0 ? "No repetir" : m == 1 ? "Cada minuto" : "Cada " + m + " minutos"; }
        static String times(int n) { return n == 0 ? "Sin límite, hasta que la pare" : n == 1 ? "1 vez más" : n + " veces más"; }
        static String summary(Context c) {
            int r = repeats(c);
            return seconds(seconds(c)) + (r == 0 ? ", sin repetir" : " · " + every(every(c)).toLowerCase() + (r < 0 ? " sin límite" : ", " + times(r)));
        }
    }
}
