package com.example.easybooks.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/**
 * Installiert eine heruntergeladene APK als Update von Easy Books über den PackageInstaller.
 *
 * Android fragt beim ersten Update nach ("Aktualisieren?"). Ab Android 12 ist Easy Books danach
 * selbst als Installationsquelle eingetragen und darf weitere Updates ohne Nachfrage einspielen.
 */
class ApkInstaller(private val context: Context) {

    private val packageManager get() = context.packageManager

    /** Ob Easy Books Apps installieren darf ("Unbekannte Apps installieren"). */
    fun canInstall(): Boolean = packageManager.canRequestPackageInstalls()

    /** Systemeinstellung, in der man Easy Books das Installieren erlaubt. */
    fun permissionIntent(): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Ob ein Update ohne Rückfrage installiert werden kann (Android 12+, Easy Books als Quelle). */
    fun canInstallSilently(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || !canInstall()) return false
        val source = runCatching { packageManager.getInstallSourceInfo(context.packageName) }.getOrNull() ?: return false
        val owner = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) source.updateOwnerPackageName else null
        return source.installingPackageName == context.packageName && (owner == null || owner == context.packageName)
    }

    /**
     * Prüft, ob [apk] wirklich ein neueres Easy Books mit demselben Signaturschlüssel ist.
     * Android würde eine fremde APK zwar auch ablehnen, so gibt es aber eine klare Meldung.
     */
    fun verify(apk: File) {
        @Suppress("DEPRECATION")
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val archive = packageManager.getPackageArchiveInfo(apk.path, flags)
            ?: throw IOException("Die heruntergeladene Datei ist keine gültige App.")
        if (archive.packageName != context.packageName) throw IOException("Die heruntergeladene App ist nicht Easy Books.")
        val installed = packageManager.getPackageInfo(context.packageName, flags)
        if (archive.longVersionCodeCompat() <= installed.longVersionCodeCompat()) {
            throw IOException("Die heruntergeladene Version ist nicht neuer als die installierte.")
        }
        val expected = signers(installed)
        val actual = signers(archive)
        if (expected.isNotEmpty() && actual.isNotEmpty() && expected != actual) {
            throw IOException("Die heruntergeladene App ist mit einem anderen Schlüssel signiert.")
        }
    }

    /** Übergibt [apk] an Android. Das Ergebnis meldet [InstallResultReceiver]. */
    fun install(apk: File) {
        val installer = packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setInstallReason(PackageManager.INSTALL_REASON_USER)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
        }
        val sessionId = installer.createSession(params)
        try {
            installer.openSession(sessionId).use { session ->
                session.openWrite("base.apk", 0, apk.length()).use { output ->
                    apk.inputStream().use { it.copyTo(output) }
                    session.fsync(output)
                }
                val intent = Intent(context, InstallResultReceiver::class.java).setPackage(context.packageName)
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                val pending = PendingIntent.getBroadcast(context, sessionId, intent, flags)
                session.commit(pending.intentSender)
            }
        } catch (e: Exception) {
            runCatching { installer.abandonSession(sessionId) }
            throw e
        }
    }

    private fun signers(info: PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.let { if (it.hasMultipleSigners()) it.apkContentsSigners else it.signingCertificateHistory }
        } else {
            @Suppress("DEPRECATION") info.signatures
        }
        val sha = MessageDigest.getInstance("SHA-256")
        return signatures.orEmpty().map { sig -> sha.digest(sig.toByteArray()).joinToString("") { "%02x".format(it) } }.toSet()
    }
}

@Suppress("DEPRECATION")
internal fun PackageInfo.longVersionCodeCompat(): Long =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) longVersionCode else versionCode.toLong()
