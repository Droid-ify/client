package com.looker.droidify.utility.notifications

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.graphics.Color
import androidx.core.app.NotificationCompat
import com.looker.droidify.R
import com.looker.droidify.installer.model.InstallState
import com.looker.droidify.utility.common.Constants.NOTIFICATION_CHANNEL_INSTALL
import com.looker.droidify.utility.common.Constants.NOTIFICATION_ID_INSTALL

fun NotificationManager.installNotification(
    packageName: String,
    notification: Notification,
) {
    notify(
        installTag(packageName),
        NOTIFICATION_ID_INSTALL,
        notification,
    )
}

fun NotificationManager.removeInstallNotification(
    packageName: String,
) {
    cancel(installTag(packageName), NOTIFICATION_ID_INSTALL)
}

private fun installTag(name: String): String = "install-${name.trim().replace(' ', '_')}"

const val SUCCESS_TIMEOUT = 5_000L

fun Context.createInstallNotification(
    appName: String,
    state: InstallState,
    isUninstall: Boolean = false,
    autoCancel: Boolean = true,
    block: NotificationCompat.Builder.() -> Unit = {},
): Notification {
    return NotificationCompat
        .Builder(this, NOTIFICATION_CHANNEL_INSTALL)
        .apply {
            setAutoCancel(autoCancel)
            setOngoing(false)
            setOnlyAlertOnce(true)
            setColor(Color.GREEN)
            when (state) {
                InstallState.Failed -> {
                    setSmallIcon(R.drawable.ic_bug_report)
                    setContentTitle(
                        if (isUninstall) {
                            "${getString(R.string.uninstall)} · $appName"
                        } else {
                            getString(R.string.installation_failed_DESC, appName)
                        },
                    )
                }

                InstallState.Pending -> {
                    setSmallIcon(R.drawable.ic_download)
                    setContentTitle(getString(R.string.downloaded_FORMAT, appName))
                    setContentText(getString(R.string.tap_to_install_DESC))
                }

                InstallState.Installing -> {
                    setSmallIcon(R.drawable.ic_download)
                    setProgress(0, 0, true)
                    setContentTitle(getString(R.string.installing_FORMAT, appName))
                }

                InstallState.Installed -> {
                    setTimeoutAfter(SUCCESS_TIMEOUT)
                    if (isUninstall) {
                        setSmallIcon(R.drawable.ic_delete)
                        setContentTitle(getString(R.string.uninstalled_application_DESC, appName))
                    } else {
                        setSmallIcon(R.drawable.ic_check)
                        setContentTitle(getString(R.string.installed_FORMAT, appName))
                    }
                }
            }
            block()
        }
        .build()
}
