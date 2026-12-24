package com.cosmicmisfits.game;

import android.app.ActivityManager;
import android.content.pm.ConfigurationInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.badlogic.gdx.backends.android.AndroidApplication;
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration;

public class AndroidLauncher extends AndroidApplication {
    private FrameLayout launchOverlay;
    private TextView launchTitle;
    private TextView launchStatus;
    private TextView closeButton;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        AndroidApplicationConfiguration config = new AndroidApplicationConfiguration();
        ActivityManager activityManager = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
        ConfigurationInfo glInfo = activityManager != null ? activityManager.getDeviceConfigurationInfo() : null;
        config.useGL30 = glInfo != null && glInfo.reqGlEsVersion >= 0x30000;
        config.useAccelerometer = false;
        config.useCompass = false;
        config.useImmersiveMode = true;

        CosmicMisfitsGame game = new CosmicMisfitsGame(new CosmicMisfitsGame.InitializationListener() {
            @Override
            public void onReady() {
                runOnUiThread(() -> {
                    FrameLayout root = (FrameLayout) findViewById(android.R.id.content);
                    if (root != null && launchOverlay != null) {
                        root.removeView(launchOverlay);
                        launchOverlay = null;
                    }
                });
            }

            @Override
            public void onFailure(Throwable error) {
                runOnUiThread(() -> showInitializationFailure(error));
            }
        });
        initialize(game, config);

        FrameLayout root = (FrameLayout) findViewById(android.R.id.content);
        launchOverlay = createLaunchOverlay();
        root.addView(launchOverlay, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
    }

    private FrameLayout createLaunchOverlay() {
        FrameLayout overlay = new FrameLayout(this);
        overlay.setBackgroundColor(Color.rgb(6, 11, 21));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams contentParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT);
        overlay.addView(content, contentParams);

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.splash_logo);
        int logoSize = dp(112);
        content.addView(logo, new LinearLayout.LayoutParams(logoSize, logoSize));

        launchTitle = new TextView(this);
        launchTitle.setText("COSMIC MISFITS");
        launchTitle.setTextColor(Color.rgb(232, 249, 255));
        launchTitle.setTextSize(26);
        launchTitle.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        launchTitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        titleParams.topMargin = dp(12);
        content.addView(launchTitle, titleParams);

        launchStatus = new TextView(this);
        launchStatus.setText("INITIALIZING ENGINE AND SHIP SYSTEMS");
        launchStatus.setTextColor(Color.rgb(102, 193, 214));
        launchStatus.setTextSize(13);
        launchStatus.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        statusParams.topMargin = dp(14);
        content.addView(launchStatus, statusParams);

        closeButton = new TextView(this);
        closeButton.setText("CLOSE");
        closeButton.setTextColor(Color.rgb(232, 249, 255));
        closeButton.setTextSize(15);
        closeButton.setGravity(Gravity.CENTER);
        closeButton.setPadding(dp(28), dp(14), dp(28), dp(14));
        closeButton.setBackgroundColor(Color.rgb(18, 114, 136));
        closeButton.setVisibility(View.GONE);
        closeButton.setOnClickListener(view -> finish());
        LinearLayout.LayoutParams closeParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        closeParams.topMargin = dp(22);
        content.addView(closeButton, closeParams);
        return overlay;
    }

    private void showInitializationFailure(Throwable error) {
        if (launchOverlay == null || launchTitle == null || launchStatus == null) return;
        String message = error == null ? null : error.getMessage();
        if (message == null || message.trim().isEmpty()) message = "The game could not finish starting.";
        if (message.length() > 180) message = message.substring(0, 180);
        launchTitle.setText("INITIALIZATION FAILED");
        launchStatus.setText(message);
        closeButton.setVisibility(View.VISIBLE);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}