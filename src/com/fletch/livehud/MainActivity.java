package com.fletch.livehud;

import android.app.Activity;
import android.app.WallpaperManager;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {
    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(Color.rgb(2, 9, 11));
        int pad = (int) (24 * getResources().getDisplayMetrics().density);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(this);
        title.setText("LIVE HUD v2");
        title.setTextColor(Color.rgb(25, 211, 218));
        title.setTextSize(34);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        TextView body = new TextView(this);
        body.setText("\nA live generative HUD wallpaper — topographic contours cycling into a firmament star field with Polaris and constellations over an ice-ring horizon, radar, waveforms and SIM telemetry, real clock and battery. DIRTY IRWIN MEDIA. No permissions, nothing leaves the tablet.\n\nIT'S ALWAYS WEDNESDAY IN FLETCHADELPHIA ;^)\n\nTap below, choose Live HUD Wallpaper in the picker, preview it, then tap Set wallpaper.\n");
        body.setTextColor(Color.rgb(190, 230, 232));
        body.setTextSize(16);
        body.setGravity(Gravity.CENTER);
        root.addView(body);

        Button button = new Button(this);
        button.setText("Set as live wallpaper");
        button.setOnClickListener(v -> {
            try {
                Intent intent = new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER);
                intent.putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                        new ComponentName(this, LiveHudWallpaperService.class));
                startActivity(intent);
            } catch (Exception e) {
                try {
                    startActivity(new Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER));
                } catch (Exception ignored) { }
            }
        });
        root.addView(button);
        setContentView(root);
    }
}
