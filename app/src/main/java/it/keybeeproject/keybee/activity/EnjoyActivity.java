package it.keybeeproject.keybee.activity;

import android.content.Intent;
import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;
import android.view.View;

import it.keybeeproject.keybee.R;
import it.keybeeproject.keybee.utility.Utility;

public class EnjoyActivity extends AppCompatActivity {

	private static final String TAG = EnjoyActivity.class.getSimpleName();

	@Override
	protected void onCreate(Bundle savedInstanceState) {
		Utility.setFadeTransitions(this);
		super.onCreate(savedInstanceState);
		setContentView(R.layout.activity_enjoy);
		Utility.fitSystemBars(this);
	}

	public void onClickOk(View view) {
		startActivity(new Intent(EnjoyActivity.this, SettingsActivity.class));
		finish();
	}

	@Override
	protected void onPause() {
		Utility.setLegacyFadeOut(this);
		super.onPause();
	}
}
