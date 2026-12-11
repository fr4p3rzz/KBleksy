package it.keybeeproject.keybee.activity;

import android.content.Intent;
import android.os.Bundle;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import android.view.View;

import it.keybeeproject.keybee.R;
import it.keybeeproject.keybee.utility.Utility;
import it.keybeeproject.keybee.utility.PrefData;

public class ThemeActivity extends AppCompatActivity {

	private static final String TAG = ThemeActivity.class.getSimpleName();

	private final ActivityResultLauncher<Intent> themeMarketLauncher = registerForActivityResult(
			new ActivityResultContracts.StartActivityForResult(), result -> {
				if (result.getResultCode() == RESULT_OK) {
					launchTutorialActivity();
				}
			});

	@Override
	protected void onCreate(Bundle savedInstanceState) {
		Utility.setFadeTransitions(this);
		super.onCreate(savedInstanceState);
		setContentView(R.layout.activity_theme);
		Utility.fitSystemBars(this);
	}

	public void onClickTheme(View view) {
		int id = view.getId();
		if (id == R.id.button_dark) {
			PrefData.setIntPrefs(ThemeActivity.this, PrefData.KEY_SELECTED_THEME_POSITION, 0);
			launchTutorialActivity();
		} else if (id == R.id.button_light) {
			PrefData.setIntPrefs(ThemeActivity.this, PrefData.KEY_SELECTED_THEME_POSITION, 1);
			launchTutorialActivity();
		} else if (id == R.id.button_more) {
			Intent intentThemeMarket = new Intent(ThemeActivity.this, ThemeMarketActivity.class);
			intentThemeMarket.putExtra(ThemeMarketActivity.MODE, ThemeMarketActivity.MODE_FIRST_LAUNCH);
			themeMarketLauncher.launch(intentThemeMarket);
		}
	}

	private void launchTutorialActivity() {
		PrefData.setBooleanPrefs(this, PrefData.KEY_IS_FL_THEME_SET_B, true);
		Intent intentTutorial = new Intent(ThemeActivity.this, TutorialActivity.class);
		intentTutorial.putExtra(TutorialActivity.MODE, TutorialActivity.MODE_FIRST_LAUNCH);
		startActivity(intentTutorial);
		finish();
	}

	@Override
	protected void onPause() {
		Utility.setLegacyFadeOut(this);
		super.onPause();
	}
}
