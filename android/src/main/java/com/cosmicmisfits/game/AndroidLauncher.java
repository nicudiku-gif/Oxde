package com.cosmicmisfits.game;

import android.os.Bundle;
import android.app.ActivityManager;
import android.content.pm.ConfigurationInfo;
import com.badlogic.gdx.backends.android.AndroidApplication;
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration;

public class AndroidLauncher extends AndroidApplication {
 @Override public void onCreate(Bundle savedInstanceState) { super.onCreate(savedInstanceState); AndroidApplicationConfiguration config = new AndroidApplicationConfiguration(); ActivityManager am=(ActivityManager)getSystemService(ACTIVITY_SERVICE); ConfigurationInfo glInfo=am!=null?am.getDeviceConfigurationInfo():null; config.useGL30=glInfo!=null&&glInfo.reqGlEsVersion>=0x30000; config.useAccelerometer=false; config.useCompass=false; config.useImmersiveMode=true; initialize(new CosmicMisfitsGame(), config); }
}