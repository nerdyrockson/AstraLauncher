package com.gathin.tvhome

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle

/** Forward the optional VIEW_INPUTS remote action to the existing Home task. */
class InputsRequestActivity : Activity() {
    override fun attachBaseContext(base: Context) =
        super.attachBaseContext(LauncherLocale.wrap(base))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startActivity(
            Intent(this, MainActivity::class.java)
                .setAction(HomeScreenActivity.ACTION_VIEW_INPUTS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        finish()
    }
}
