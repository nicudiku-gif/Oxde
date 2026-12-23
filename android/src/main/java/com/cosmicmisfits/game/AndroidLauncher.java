package com.cosmicmisfits.game;

import android.os.Bundle;
import com.badlogic.gdx.backends.android.AndroidApplication;
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration;

public class AndroidLauncher extends AndroidApplication {
 @Override public void onCreate(Bundle savedInstanceState) { super.onCreate(savedInstanceState); AndroidApplicationConfiguration config = new AndroidApplicationConfiguration(); config.useGL30=true; config.useAccelerometer=false; config.useCompass=false; config.useImmersiveMode=true; initialize(new CosmicMisfitsGame(), config); }
}