package com.darkominer;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.ArrayDeque;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final String PREFS = "darko_miner_state";
    private SharedPreferences prefs;
    private TextView stateView, poolView, hashView, sharesView, uptimeView, logsView;
    private ScrollView logsScroll;
    private boolean receiverRegistered = false;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable clockTick = new Runnable() {
        @Override public void run() {
            updateUptime();
            handler.postDelayed(this, 1000);
        }
    };

    private final BroadcastReceiver minerReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            refreshScreen(true);
        }
    };

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        // Keep the display awake while DARKO MINER is visible in the foreground.
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        buildScreen();
        refreshScreen(true);
    }

    private void buildScreen() {
        ScrollView page = new ScrollView(this);
        page.setFillViewport(true);
        page.setBackgroundColor(Color.rgb(13, 18, 27));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(24), dp(20), dp(24));
        page.addView(content);

        TextView title = new TextView(this);
        title.setText("DARKO MINER");
        title.setTextColor(Color.WHITE);
        title.setTextSize(27);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 0, 0, dp(5));
        content.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Moniteur du moteur XMRig • ARM64");
        subtitle.setTextColor(Color.LTGRAY);
        subtitle.setTextSize(13);
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(0, 0, 0, dp(8));
        content.addView(subtitle);

        TextView awakeInfo = new TextView(this);
        awakeInfo.setText("ÉCRAN MAINTENU ALLUMÉ tant que cette application reste ouverte.");
        awakeInfo.setTextColor(0xff77c9b0);
        awakeInfo.setTextSize(12);
        awakeInfo.setGravity(Gravity.CENTER);
        awakeInfo.setPadding(0, 0, 0, dp(18));
        content.addView(awakeInfo);

        LinearLayout statusCard = card(content, "ÉTAT DU MINAGE");
        stateView = value(statusCard, "ARRÊTÉ", 22, Color.WHITE);
        poolView = value(statusCard, "Pool : non connecté", 14, Color.LTGRAY);
        uptimeView = value(statusCard, "Durée : 00:00:00", 14, Color.LTGRAY);

        LinearLayout statsCard = card(content, "STATISTIQUES");
        hashView = value(statsCard, "Hashrate : en attente", 19, Color.WHITE);
        sharesView = value(statsCard, "Shares acceptées : 0   •   refusées : 0", 14, Color.LTGRAY);

        Button start = makeButton("DÉMARRER LE MINAGE", 0xff147d64);
        content.addView(start, matchWrap());
        start.setOnClickListener(v -> {
            Intent intent = new Intent(this, MinerService.class).setAction(MinerService.ACTION_START);
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent);
            else startService(intent);
            stateView.setText("DÉMARRAGE DEMANDÉ");
        });

        Button stop = makeButton("ARRÊTER LE MINAGE", 0xff9b3d46);
        content.addView(stop, matchWrap());
        stop.setOnClickListener(v -> {
            Intent intent = new Intent(this, MinerService.class).setAction(MinerService.ACTION_STOP);
            startService(intent);
            stateView.setText("ARRÊT DEMANDÉ");
        });

        LinearLayout logCard = card(content, "JOURNAL D'ACTIVITÉ");
        TextView logHint = value(logCard,
                "Les messages de XMRig apparaissent ici. Les dernières lignes sont conservées dans l'application.",
                12, Color.LTGRAY);
        logsScroll = new ScrollView(this);
        logsScroll.setBackgroundColor(0xff0a0e14);
        logsView = new TextView(this);
        logsView.setTextColor(0xffb8e4d6);
        logsView.setTextSize(11);
        logsView.setTypeface(android.graphics.Typeface.MONOSPACE);
        logsView.setPadding(dp(10), dp(10), dp(10), dp(10));
        logsView.setTextIsSelectable(true);
        logsScroll.addView(logsView);
        logCard.addView(logsScroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(230)));

        Button share = makeButton("PARTAGER LES LOGS", 0xff344b68);
        content.addView(share, matchWrap());
        share.setOnClickListener(v -> shareLogs());

        Button clear = makeButton("EFFACER L'HISTORIQUE", 0xff424a55);
        content.addView(clear, matchWrap());
        clear.setOnClickListener(v -> {
            File file = new File(getFilesDir(), "darkominer.log");
            if (file.exists()) file.delete();
            refreshScreen(true);
        });

        TextView warning = new TextView(this);
        warning.setText("Attention : RandomX sollicite fortement le processeur. Le téléphone peut chauffer et la batterie se dégrader. Arrête le minage si l'appareil devient trop chaud.");
        warning.setTextColor(0xffffcc80);
        warning.setTextSize(12);
        warning.setPadding(dp(4), dp(16), dp(4), 0);
        content.addView(warning);

        setContentView(page);
    }

    private LinearLayout card(LinearLayout parent, String heading) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(12), dp(14), dp(14));
        box.setBackgroundColor(0xff1b2533);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(14);
        parent.addView(box, lp);

        TextView label = new TextView(this);
        label.setText(heading);
        label.setTextColor(0xff77c9b0);
        label.setTextSize(12);
        label.setLetterSpacing(0.08f);
        label.setPadding(0, 0, 0, dp(8));
        box.addView(label);
        return box;
    }

    private TextView value(LinearLayout parent, String text, int size, int color) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setPadding(0, dp(3), 0, dp(3));
        parent.addView(view);
        return view;
    }

    private Button makeButton(String label, int tint) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextColor(Color.WHITE);
        button.setBackgroundTintList(ColorStateList.valueOf(tint));
        button.setAllCaps(false);
        return button;
    }

    private LinearLayout.LayoutParams matchWrap() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        return lp;
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override protected void onResume() {
        super.onResume();
        IntentFilter filter = new IntentFilter(MinerService.ACTION_UPDATE);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(minerReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(minerReceiver, filter);
        }
        receiverRegistered = true;
        refreshScreen(true);
        handler.post(clockTick);
    }

    @Override protected void onPause() {
        handler.removeCallbacks(clockTick);
        if (receiverRegistered) {
            unregisterReceiver(minerReceiver);
            receiverRegistered = false;
        }
        super.onPause();
    }

    private void refreshScreen(boolean refreshLogs) {
        if (prefs == null || stateView == null) return;
        String state = prefs.getString("state", "ARRÊTÉ");
        String pool = prefs.getString("pool_state", "non connecté");
        String hash = prefs.getString("hashrate", "en attente de mesures");
        long accepted = prefs.getLong("accepted", 0);
        long rejected = prefs.getLong("rejected", 0);

        stateView.setText(state);
        poolView.setText("Pool : " + pool);
        hashView.setText("Hashrate : " + hash);
        sharesView.setText(String.format(Locale.FRANCE,
                "Shares acceptées : %d   •   refusées : %d", accepted, rejected));
        updateUptime();

        if (refreshLogs) {
            logsView.setText(readLogTail());
            logsScroll.post(() -> logsScroll.fullScroll(View.FOCUS_DOWN));
        }
    }

    private void updateUptime() {
        if (uptimeView == null || prefs == null) return;
        long started = prefs.getLong("started_at", 0);
        if (started <= 0 || !prefs.getString("state", "").equals("EN COURS")) {
            uptimeView.setText("Durée : 00:00:00");
            return;
        }
        long seconds = Math.max(0, (System.currentTimeMillis() - started) / 1000);
        long hours = seconds / 3600;
        long minutes = (seconds % 3600) / 60;
        long secs = seconds % 60;
        uptimeView.setText(String.format(Locale.FRANCE,
                "Durée : %02d:%02d:%02d", hours, minutes, secs));
    }

    private String readLogTail() {
        File file = new File(getFilesDir(), "darkominer.log");
        if (!file.exists()) return "Aucun message pour le moment.\nAppuie sur DÉMARRER pour lancer le moteur.";
        ArrayDeque<String> lines = new ArrayDeque<>();
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (lines.size() >= 120) lines.removeFirst();
                lines.addLast(line);
            }
        } catch (Exception error) {
            return "Impossible de lire le journal : " + error.getMessage();
        }
        StringBuilder out = new StringBuilder();
        for (String line : lines) out.append(line).append('\n');
        return out.toString();
    }

    private void shareLogs() {
        String logs = readLogTail();
        String report = "DARKO MINER\n"
                + "État : " + prefs.getString("state", "inconnu") + "\n"
                + "Pool : " + prefs.getString("pool_state", "inconnu") + "\n"
                + "Hashrate : " + prefs.getString("hashrate", "inconnu") + "\n\n"
                + logs;
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_SUBJECT, "Journal DARKO MINER");
        send.putExtra(Intent.EXTRA_TEXT, report);
        startActivity(Intent.createChooser(send, "Partager le rapport DARKO MINER"));
    }
}
