package com.looker.droidify

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.core.net.toUri
import com.looker.droidify.data.model.PackageName
import com.looker.droidify.data.model.toPackageName
import com.looker.droidify.di.ApplicationScope
import com.looker.droidify.installer.InstallManager
import com.looker.droidify.installer.model.InstallItem
import com.looker.droidify.utility.common.cache.Cache
import com.looker.droidify.utility.common.getInstallPackageName
import com.looker.droidify.utility.getParcelableExtraCompat
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@AndroidEntryPoint
class InstallActivity : ComponentActivity() {

    @Inject
    lateinit var installer: InstallManager

    @Inject
    @ApplicationScope
    lateinit var appScope: CoroutineScope

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Don't replay the request when the activity is recreated
        if (savedInstanceState == null) handleIntent(intent)
        finish()
    }

    private fun handleIntent(intent: Intent?) {
        when (intent?.action) {
            ACTION_INSTALL -> install(intent)
            ACTION_PROMPT -> prompt(intent)
        }
    }

    private fun install(intent: Intent) {
        val packageName = intent.getInstallPackageName ?: return
        val cacheFile = intent.getStringExtra(EXTRA_CACHE_FILE_NAME)
            ?.takeIf(Cache::isReleaseFileName) ?: return
        val installItem = InstallItem(
            packageName = packageName.toPackageName(),
            appName = intent.getStringExtra(EXTRA_APP_NAME) ?: packageName,
            installFileName = cacheFile,
        )
        // Activity is finished right away, the install has to outlive it
        appScope.launch { installer install installItem }
    }

    private fun prompt(intent: Intent) {
        val prompt: Intent = intent.getParcelableExtraCompat(EXTRA_PROMPT) ?: return
        try {
            startActivity(prompt)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to launch prompt", e)
            intent.getInstallPackageName?.let { installer setFailed it.toPackageName() }
        }
    }

    companion object {
        private const val TAG = "InstallActivity"

        private const val ACTION_INSTALL = "${BuildConfig.APPLICATION_ID}.intent.action.INSTALL"
        private const val ACTION_PROMPT = "${BuildConfig.APPLICATION_ID}.intent.action.PROMPT"
        private const val EXTRA_CACHE_FILE_NAME =
            "${BuildConfig.APPLICATION_ID}.intent.extra.CACHE_FILE_NAME"
        private const val EXTRA_APP_NAME = "${BuildConfig.APPLICATION_ID}.intent.extra.APP_NAME"
        private const val EXTRA_PROMPT = "${BuildConfig.APPLICATION_ID}.intent.extra.PROMPT"

        fun installPendingIntent(
            context: Context,
            packageName: String,
            appName: String,
            cacheFileName: String,
        ): PendingIntent {
            val intent = Intent(context, InstallActivity::class.java)
                .setAction(ACTION_INSTALL)
                .setData("package:$packageName".toUri())
                .putExtra(EXTRA_CACHE_FILE_NAME, cacheFileName)
                .putExtra(EXTRA_APP_NAME, appName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            return PendingIntent.getActivity(context, 0, intent, flags)
        }

        fun launchPrompt(context: Context, prompt: Intent, packageName: PackageName? = null) {
            val intent = Intent(context, InstallActivity::class.java)
                .setAction(ACTION_PROMPT)
                .putExtra(EXTRA_PROMPT, prompt)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (packageName != null) intent.setData("package:${packageName.name}".toUri())
            context.startActivity(intent)
        }
    }
}
