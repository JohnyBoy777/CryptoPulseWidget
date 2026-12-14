package com.steppebeat.player;

import android.app.Application;

public class StepBeatApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        CrashLog.install(this);
    }
}
