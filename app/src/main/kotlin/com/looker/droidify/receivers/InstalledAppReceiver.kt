package com.looker.droidify.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.looker.droidify.database.Database
import com.looker.droidify.datastore.SettingsRepository
import com.looker.droidify.di.ApplicationScope
import com.looker.droidify.di.IoDispatcher
import com.looker.droidify.utility.common.Constants
import com.looker.droidify.utility.common.cache.Cache
import com.looker.droidify.utility.common.extension.getPackageInfoCompat
import com.looker.droidify.utility.common.extension.notificationManager
import com.looker.droidify.utility.extension.toInstalledItem
import com.looker.droidify.utility.notifications.updatesAvailableNotification
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@AndroidEntryPoint
class InstalledAppReceiver(
    private val packageManager: PackageManager,
) : BroadcastReceiver() {

    @Inject
    lateinit var settings: SettingsRepository

    @Inject
    @ApplicationScope
    lateinit var scope: CoroutineScope

    @Inject
    @IoDispatcher
    lateinit var ioDispatcher: CoroutineDispatcher

    private val singleThread by lazy { ioDispatcher.limitedParallelism(1) }

    override fun onReceive(context: Context, intent: Intent) {
        val packageName = intent.data?.let { uri ->
            if (uri.scheme == "package") uri.schemeSpecificPart else null
        }
        if (packageName == null) return

        val appContext = context.applicationContext
        val pendingResult = goAsync()
        scope.launch(singleThread) {
            try {
                handle(appContext, intent.action, intent, packageName)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun handle(
        context: Context,
        action: String?,
        intent: Intent,
        packageName: String,
    ) {
        if (action == Intent.ACTION_PACKAGE_REMOVED) {
            if (!intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) { // AKA updating
                Database.InstalledAdapter.delete(packageName)
                refreshNotification(context)
            }
        } else if (action == Intent.ACTION_PACKAGE_ADDED) {
            val packageInfo = packageManager.getPackageInfoCompat(packageName) ?: return
            val installed = packageInfo.toInstalledItem()
            Database.InstalledAdapter.put(installed)

            // Delete apk on install, always
            Database.ProductAdapter.get(packageName, null)
                .flatMap { it.releases }
                .filter { it.versionCode == installed.versionCode }
                .forEach { Cache.getReleaseFile(context, it.cacheFileName).delete() }

            refreshNotification(context)
        }
    }

    private suspend fun refreshNotification(context: Context) {
        val nm = context.notificationManager ?: return
        val hasUpdateNotifications = nm.activeNotifications.any { it.id == Constants.NOTIFICATION_ID_UPDATES }
        if (!hasUpdateNotifications) return
        val settings = settings.getInitial()
        val updates = Database.ProductAdapter.getUpdates(settings.ignoreSignature)
        if (!settings.notifyUpdate || updates.isEmpty()) {
            nm.cancel(Constants.NOTIFICATION_ID_UPDATES)
        } else {
            nm.notify(
                Constants.NOTIFICATION_ID_UPDATES,
                updatesAvailableNotification(context, updates),
            )
        }
    }
}
