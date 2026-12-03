package com.zarc.vault.core

import android.app.admin.DeviceAdminReceiver

/**
 * The device administration hook Zarc uses for one purpose only: blocking the
 * uninstallation of the app itself when the device allows it.
 *
 * Android only grants that power to an app that was provisioned as a Device
 * Owner (or Profile Owner) by an enterprise setup - a factory reset plus a
 * QR/NFC/ADB provisioning step. A normally installed app can never promote
 * itself, which is why [UninstallProtection] reports the capability instead of
 * pretending the setting exists everywhere.
 *
 * The receiver declares no policy that Zarc would ever invoke: no remote
 * wipe, no password rules, no forced lock. It exists so the platform knows
 * that an administration component is present.
 */
class ZarcDeviceAdmin : DeviceAdminReceiver()