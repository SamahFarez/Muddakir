package com.hifzjourney.app;

import android.os.Bundle;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(SideBubblePlugin.class);
        super.onCreate(savedInstanceState);
    }
}
