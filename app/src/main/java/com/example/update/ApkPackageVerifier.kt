package com.example.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.os.Build
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

interface ApkVerifier {
    fun verifyApk(
        apkFile: File,
        expectedManifest: UpdateManifest,
        installedVersion: InstalledAppVersion
    ): ApkVerificationResult
}

class AndroidApkVerifier(context: Context) : ApkVerifier {

    private val appContext = context.applicationContext

    override fun verifyApk(
        apkFile: File,
        expectedManifest: UpdateManifest,
        installedVersion: InstalledAppVersion
    ): ApkVerificationResult {
        if (!apkFile.exists() || !apkFile.isFile || apkFile.length() < 1024L) {
            return ApkVerificationResult.Invalid("Downloaded file is missing or not a valid APK.")
        }

        if (!hasZipMagicBytes(apkFile)) {
            return ApkVerificationResult.Invalid("Downloaded file is corrupted or not an APK archive.")
        }

        if (expectedManifest.sha256.isNotBlank()) {
            val actualSha256 = computeSha256Hex(apkFile)
            if (!actualSha256.equals(expectedManifest.sha256, ignoreCase = true)) {
                return ApkVerificationResult.Invalid("APK checksum verification failed. Download may be corrupted.")
            }
        }

        val pm = appContext.packageManager
        val archiveInfo = readPackageArchiveInfo(pm, apkFile.absolutePath)
            ?: return ApkVerificationResult.Invalid("Android could not read the downloaded APK package.")

        if (archiveInfo.packageName != installedVersion.packageName) {
            return ApkVerificationResult.Invalid(
                "APK package (${archiveInfo.packageName}) does not match this app."
            )
        }

        val archiveVersionCode = extractVersionCode(archiveInfo)
        val archiveVersionName = archiveInfo.versionName.orEmpty().trim()
        if (!UpdateVersionComparator.isArchiveNewerThanInstalled(archiveVersionCode, archiveVersionName, installedVersion)) {
            return ApkVerificationResult.Invalid(
                "Downloaded APK ($archiveVersionName) is not newer than the installed version (${installedVersion.versionName})."
            )
        }

        if (expectedManifest.versionCode > 0L && archiveVersionCode != expectedManifest.versionCode) {
            return ApkVerificationResult.Invalid(
                "Downloaded APK build ($archiveVersionCode) does not match manifest (${expectedManifest.versionCode})."
            )
        }
        if (expectedManifest.versionName.isNotBlank() && archiveVersionName.isNotBlank() &&
            UpdateVersionComparator.compareVersionNames(archiveVersionName, expectedManifest.versionName) != 0
        ) {
            return ApkVerificationResult.Invalid(
                "Downloaded APK version ($archiveVersionName) does not match release (${expectedManifest.versionName})."
            )
        }

        val installedSigners = readInstalledSignerDigests(pm, installedVersion.packageName)
        if (installedSigners.isNotEmpty()) {
            val archiveSigners = extractSignerDigests(archiveInfo)
            if (archiveSigners.isEmpty() || archiveSigners.intersect(installedSigners).isEmpty()) {
                return ApkVerificationResult.Invalid(
                    "APK signing certificate does not match the installed app. Installation blocked for safety."
                )
            }
        }

        return ApkVerificationResult.Valid
    }

    private fun hasZipMagicBytes(file: File): Boolean {
        val header = ByteArray(4)
        FileInputStream(file).use { input ->
            if (input.read(header) != 4) return false
        }
        return header[0] == 0x50.toByte() &&
            header[1] == 0x4B.toByte() &&
            header[2] == 0x03.toByte() &&
            header[3] == 0x04.toByte()
    }

    private fun computeSha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        FileInputStream(file).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    @Suppress("DEPRECATION")
    private fun readPackageArchiveInfo(pm: PackageManager, apkPath: String): PackageInfo? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val flags = PackageManager.GET_SIGNING_CERTIFICATES.toLong() or PackageManager.GET_SIGNATURES.toLong()
            pm.getPackageArchiveInfo(apkPath, PackageManager.PackageInfoFlags.of(flags))
                ?: pm.getPackageArchiveInfo(
                    apkPath,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
                )
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pm.getPackageArchiveInfo(
                apkPath,
                PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_SIGNATURES
            ) ?: pm.getPackageArchiveInfo(apkPath, PackageManager.GET_SIGNING_CERTIFICATES)
        } else {
            pm.getPackageArchiveInfo(apkPath, PackageManager.GET_SIGNATURES)
        }
    }

    @Suppress("DEPRECATION")
    private fun readInstalledSignerDigests(pm: PackageManager, packageName: String): Set<String> {
        val info = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val flags = PackageManager.GET_SIGNING_CERTIFICATES.toLong() or PackageManager.GET_SIGNATURES.toLong()
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(flags))
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pm.getPackageInfo(
                    packageName,
                    PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_SIGNATURES
                )
            } else {
                pm.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
            }
        }.getOrNull() ?: return emptySet()
        return extractSignerDigests(info)
    }

    @Suppress("DEPRECATION")
    private fun extractVersionCode(info: PackageInfo): Long {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            info.versionCode.toLong()
        }
    }

    @Suppress("DEPRECATION")
    private fun extractSignerDigests(info: PackageInfo): Set<String> {
        val signatures: Array<Signature> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo
            val modern = when {
                signingInfo == null -> null
                signingInfo.hasMultipleSigners() -> signingInfo.apkContentsSigners
                else -> signingInfo.signingCertificateHistory
            }
            if (!modern.isNullOrEmpty()) modern else (info.signatures ?: emptyArray())
        } else {
            info.signatures ?: emptyArray()
        }
        return signatures.map { sig ->
            val sha = MessageDigest.getInstance("SHA-256").digest(sig.toByteArray())
            sha.joinToString("") { "%02x".format(it) }
        }.toSet()
    }
}
