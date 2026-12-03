package com.zarc.vault.core

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context

/**
 * Whether uninstalling the app can be blocked, and the switch that does it.
 *
 * The honest boundary of what Android allows:
 *
 * * **Uninstall can be blocked** - but only by a Device Owner or Profile
 *   Owner, using [DevicePolicyManager.setUninstallBlocked]. Ownership is
 *   granted by provisioning, not by the app: a phone that was not provisioned
 *   for Zarc cannot gain it after the fact.
 * * **"Clear app data" cannot be blocked at all.** There is no API - for a
 *   device owner or anyone else - that stops the user (or another app with
 *   device-admin rights) from wiping an app's data, and a factory reset
 *   destroys everything unconditionally. No setting can change that.
 * * **Third-party "cleaner" apps** can only remove the app if they hold
 *   device-admin rights themselves or the device is rooted; Zarc cannot
 *   defend against root.
 *
 * This is why the app ships the encrypted backup: a backup the user owns is
 * the only material that genuinely survives the sandbox being deleted.
 */
class UninstallProtection(private val context: Context) {

    /** What this device allows. */
    enum class Status {
        /** No administration rights: no uninstall blocking is possible. */
        UNAVAILABLE,

        /** The app is the profile owner of a work profile. */
        PROFILE_OWNER,

        /** The app is the device owner of the whole device. */
        DEVICE_OWNER,
        ;

        /** Whether uninstall blocking is possible at all. */
        val canBlockUninstall: Boolean get() = this != UNAVAILABLE
    }

    private val policy: DevicePolicyManager =
        context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager

    private val admin: ComponentName =
        ComponentName(context.applicationContext, ZarcDeviceAdmin::class.java)

    /** What this device currently allows. */
    fun status(): Status {
        val packageName = context.packageName
        return when {
            policy.isDeviceOwnerApp(packageName) -> Status.DEVICE_OWNER
            policy.isProfileOwnerApp(packageName) -> Status.PROFILE_OWNER
            else -> Status.UNAVAILABLE
        }
    }

    /** Whether uninstalling Zarc is currently blocked on this device. */
    fun isUninstallBlocked(): Boolean =
        status().canBlockUninstall && policy.isUninstallBlocked(admin, context.packageName)

    /**
     * Block (or unblock) the uninstallation of Zarc.
     *
     * @return true when the platform accepted the change.
     */
    fun setUninstallBlocked(blocked: Boolean): Boolean {
        if (!status().canBlockUninstall) return false
        return runCatching {
            policy.setUninstallBlocked(admin, context.packageName, blocked)
            true
        }.getOrDefault(false)
    }
}