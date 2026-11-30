package it.keybeeproject.keybee;

import android.app.Application;
import androidx.appcompat.app.AppCompatDelegate;
import it.keybeeproject.keybee.utility.PrefData;

public class KeybeeApplication extends Application {

	private static final String TAG = KeybeeApplication.class.getSimpleName();

	@Override
	public void onCreate() {
		super.onCreate();

		AppCompatDelegate.setCompatVectorFromResourcesEnabled(true);


		if (!PrefData.getBooleanPrefs(this, PrefData.KEY_IS_DOWNLOAD_EVENT_SENT_B)) {
			PrefData.setBooleanPrefs(this, PrefData.KEY_IS_DOWNLOAD_EVENT_SENT_B, true);
    	}
	}

}
