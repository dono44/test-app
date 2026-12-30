package com.darkominer;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.view.Gravity;

public class MainActivity extends Activity {
    private TextView status;

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(28, 36, 28, 28);
        layout.setGravity(Gravity.CENTER_HORIZONTAL);

        TextView title = new TextView(this);
        title.setText("DARKO MINER");
        title.setTextSize(27);
        title.setGravity(Gravity.CENTER);
        layout.addView(title);

        TextView info = new TextView(this);
        info.setText("ARM64 • XMRig • UnMineable\nDOT wallet configured");
        info.setTextSize(15);
        info.setPadding(0, 20, 0, 20);
        layout.addView(info);

        status = new TextView(this);
        status.setText("État : arrêté");
        status.setTextSize(17);
        layout.addView(status);

        Button start = new Button(this);
        start.setText("DÉMARRER LE MINAGE");
        layout.addView(start);

        Button stop = new Button(this);
        stop.setText("ARRÊTER LE MINAGE");
        layout.addView(stop);

        TextView warning = new TextView(this);
        warning.setText("\nAttention : le minage sur téléphone peut provoquer une forte chauffe, une consommation élevée et une usure accélérée de la batterie. Surveillez la température. Le moteur doit être présent dans le paquet natif ARM64.");
        warning.setTextSize(13);
        layout.addView(warning);

        setContentView(layout);

        start.setOnClickListener(v -> {
            Intent intent = new Intent(this, MinerService.class)
                    .setAction(MinerService.ACTION_START);
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                startForegroundService(intent);
            } else {
                startService(intent);
            }
            status.setText("État : démarrage demandé");
        });

        stop.setOnClickListener(v -> {
            Intent intent = new Intent(this, MinerService.class)
                    .setAction(MinerService.ACTION_STOP);
            startService(intent);
            status.setText("État : arrêt demandé");
        });
    }
}
