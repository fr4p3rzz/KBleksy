package it.keybeeproject.keybee.utility;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.res.Resources;
import android.net.Uri;
import android.os.Build;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.graphics.Insets;
import androidx.core.os.LocaleListCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import android.util.Log;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Created by c161 on 21/07/16.
 */
public class Utility {

	private static final String TAG = Utility.class.getSimpleName();

	public static int dpToPx(int dp) {
		return Math.round(dp * Resources.getSystem().getDisplayMetrics().density);
	}

	public static void changeLanguage(String languageTag) {
		LocaleListCompat locales = LocaleListCompat.forLanguageTags(languageTag);
		if (!locales.equals(AppCompatDelegate.getApplicationLocales())) {
			AppCompatDelegate.setApplicationLocales(locales);
		}
	}

	public static void setFadeTransitions(Activity activity) {
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
			activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, android.R.anim.fade_in,
					android.R.anim.fade_out);
			activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, android.R.anim.fade_out);
			return;
		}
		overrideLegacyTransition(activity, android.R.anim.fade_in);
	}

	public static void setLegacyFadeOut(Activity activity) {
		if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
			overrideLegacyTransition(activity, 0);
		}
	}

	public static void fitSystemBars(AppCompatActivity activity) {
		if (activity.getSupportActionBar() == null) {
			WindowCompat.getInsetsController(activity.getWindow(), activity.getWindow().getDecorView())
					.setAppearanceLightStatusBars(true);
		}
		View content = activity.findViewById(android.R.id.content);
		ViewCompat.setOnApplyWindowInsetsListener(content, (view, windowInsets) -> {
			Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars()
					| WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
			view.setPadding(insets.left, insets.top, insets.right, insets.bottom);
			return WindowInsetsCompat.CONSUMED;
		});
	}

	@SuppressWarnings("deprecation")
	private static void overrideLegacyTransition(Activity activity, int enterAnimation) {
		activity.overridePendingTransition(enterAnimation, android.R.anim.fade_out);
	}

	public static void openLinkInBrowser(Context context, String url) {
		context.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
	}

	public static String getStringDate(Date date) {
		String dateString = null;
		try {
			dateString = new SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(date);
		} catch (Exception e) {
			Log.e(TAG, "getStringDate Exception:" + e.toString());
		}
		return dateString;
	}

	/**
	 * Common dialog to show for alerts.
	 *
	 * @param context
	 * @param title
	 * @param message
	 * @return
	 */
	public static AlertDialog alert(Context context, String title, String message) {
		AlertDialog.Builder builder = new AlertDialog.Builder(context);
		if (title != null) {
			builder.setTitle(title);
		}
		if (message != null) {
			builder.setMessage(message);
		}
		AlertDialog dialog = builder.setPositiveButton("OK", null).create();
		dialog.show();
		return dialog;
	}
}
