package com.hifzjourney.app;

import android.content.Intent;
import android.os.Bundle;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(SideBubblePlugin.class);
        super.onCreate(savedInstanceState);
        keepGo(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        keepGo(intent);
    }

    private void keepGo(Intent i) {
        if (i == null) return;
        String go = i.getStringExtra("qj_go");
        if (go != null && !go.isEmpty()) {
            Scheduler.prefs(this).edit().putString("launch_go", go).apply();
            i.removeExtra("qj_go");
        }
    }
}
