package com.hcdc.ecomp;

import android.app.Application;

public class EcompApplication extends Application {
    @Override public void onCreate() {
        super.onCreate();
        // The retired device-only login is not a Firebase account.
        getSharedPreferences("store_demo", MODE_PRIVATE).edit().clear().apply();
    }
}
