package com.example.update

import java.net.URI

object TrustedGitHubUrlValidator {

    private val allowedHosts = setOf(
        "github.com",
        "api.github.com",
        "raw.githubusercontent.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
        "github-releases.githubusercontent.com",
        "codeload.github.com"
    )

    private val repoSegmentRegex = Regex("^[A-Za-z0-9_.-]{1,100}$")

    fun normalizeGitHubRepoSlug(rawInput: String): String? {
        var cleaned = rawInput.trim()
        if (cleaned.isEmpty()) return null
        if (cleaned.startsWith("https://github.com/", ignoreCase = true)) {
            cleaned = cleaned.substring("https://github.com/".length)
        } else if (cleaned.startsWith("http://github.com/", ignoreCase = true)) {
            cleaned = cleaned.substring("http://github.com/".length)
        } else if (cleaned.contains("://")) {
            return null
        }
        cleaned = cleaned.trim('/')
        if (cleaned.endsWith(".git", ignoreCase = true)) {
            cleaned = cleaned.dropLast(4)
        }
        val parts = cleaned.split('/').filter { it.isNotBlank() }
        if (parts.size != 2) return null
        val (owner, repo) = parts
        if (!repoSegmentRegex.matches(owner) || !repoSegmentRegex.matches(repo)) return null
        if (owner == "." || owner == ".." || repo == "." || repo == "..") return null
        return "$owner/$repo"
    }

    fun isTrustedGitHubUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return false
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return false
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        if (uri.userInfo != null) return false
        if (uri.port != -1 && uri.port != 443) return false
        val host = uri.host?.lowercase() ?: return false
        return host in allowedHosts
    }

    fun isTrustedApkDownloadUrl(rawUrl: String): Boolean {
        if (!isTrustedGitHubUrl(rawUrl)) return false
        val uri = runCatching { URI(rawUrl.trim()) }.getOrNull() ?: return false
        val host = uri.host?.lowercase().orEmpty()
        val path = uri.path.orEmpty()
        if (path.isBlank()) return false
        if (host == "objects.githubusercontent.com" ||
            host == "release-assets.githubusercontent.com" ||
            host == "github-releases.githubusercontent.com"
        ) {
            return true
        }
        return path.endsWith(".apk", ignoreCase = true)
    }

    fun isValidSha256Hex(sha256: String): Boolean {
        val trimmed = sha256.trim()
        return trimmed.length == 64 && trimmed.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
    }
}

object UpdateVersionComparator {

    fun normalizeVersionName(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.startsWith("v", ignoreCase = true)) {
            trimmed.substring(1).trim()
        } else {
            trimmed
        }
    }

    fun compareVersionNames(candidate: String, baseline: String): Int {
        val left = parseNumericParts(normalizeVersionName(candidate))
        val right = parseNumericParts(normalizeVersionName(baseline))
        if (left.isEmpty() || right.isEmpty()) {
            return normalizeVersionName(candidate).compareTo(normalizeVersionName(baseline), ignoreCase = true)
        }
        val maxLen = maxOf(left.size, right.size)
        for (i in 0 until maxLen) {
            val l = left.getOrElse(i) { 0L }
            val r = right.getOrElse(i) { 0L }
            if (l != r) return l.compareTo(r)
        }
        return 0
    }

    fun isUpdateAvailable(manifest: UpdateManifest, installed: InstalledAppVersion): Boolean {
        if (manifest.apkUrl.isBlank()) return false
        return if (manifest.versionCode > 0L) {
            when {
                manifest.versionCode > installed.versionCode -> true
                manifest.versionCode < installed.versionCode -> false
                else -> compareVersionNames(manifest.versionName, installed.versionName) > 0
            }
        } else {
            compareVersionNames(manifest.versionName, installed.versionName) > 0
        }
    }

    fun isArchiveNewerThanInstalled(
        archiveVersionCode: Long,
        archiveVersionName: String,
        installed: InstalledAppVersion
    ): Boolean {
        if (archiveVersionCode <= 0L) return false
        if (archiveVersionCode > installed.versionCode) return true
        if (archiveVersionCode < installed.versionCode) return false
        return compareVersionNames(archiveVersionName, installed.versionName) > 0
    }

    private fun parseNumericParts(version: String): List<Long> {
        val core = version.substringBefore('-').substringBefore('+')
        if (core.isBlank()) return emptyList()
        return core.split('.').mapNotNull { segment ->
            val digits = segment.takeWhile { it.isDigit() }
            digits.toLongOrNull()
        }
    }
}

object UpdateManifestParser {

    fun parseManifestJson(json: String): UpdateManifest {
        val root = SimpleJsonParser(json).parseObject()
        val versionCode = (root["versionCode"] as? Number)?.toLong() ?: 0L
        val versionName = (root["versionName"] as? String).orEmpty().trim()
        val apkUrl = (root["apkUrl"] as? String).orEmpty().trim()
        val releaseNotes = (root["releaseNotes"] as? String).orEmpty().trim()
        val rawSha = (root["sha256"] as? String).orEmpty().trim()
        val sha256 = rawSha.removePrefix("sha256:").trim()

        if (versionName.isBlank() && versionCode <= 0L) {
            throw IllegalArgumentException("Update manifest does not specify a valid version.")
        }
        if (apkUrl.isNotBlank() && !TrustedGitHubUrlValidator.isTrustedApkDownloadUrl(apkUrl)) {
            throw IllegalArgumentException("Update APK URL is not from an official trusted GitHub source.")
        }
        if (sha256.isNotBlank() && !TrustedGitHubUrlValidator.isValidSha256Hex(sha256)) {
            throw IllegalArgumentException("Update manifest contains an invalid SHA-256 checksum.")
        }

        return UpdateManifest(
            versionCode = versionCode,
            versionName = UpdateVersionComparator.normalizeVersionName(versionName),
            apkUrl = apkUrl,
            releaseNotes = releaseNotes,
            sha256 = sha256.lowercase()
        )
    }

    fun parseGitHubLatestReleaseJson(json: String): UpdateManifest? {
        val root = SimpleJsonParser(json).parseObject()
        val isDraft = root["draft"] as? Boolean ?: false
        val isPrerelease = root["prerelease"] as? Boolean ?: false
        if (isDraft || isPrerelease) return null

        val tagName = (root["tag_name"] as? String).orEmpty().trim()
        val releaseName = (root["name"] as? String).orEmpty().trim()
        val body = (root["body"] as? String).orEmpty().trim()

        val rawVersion = tagName.ifBlank { releaseName }
        val normalizedVersion = UpdateVersionComparator.normalizeVersionName(rawVersion)
        if (normalizedVersion.isBlank()) return null

        val assets = (root["assets"] as? List<*>)?.mapNotNull { it as? Map<*, *> }.orEmpty()
        val apkAsset = assets.firstOrNull { asset ->
            val name = (asset["name"] as? String).orEmpty()
            val url = (asset["browser_download_url"] as? String).orEmpty()
            name.endsWith(".apk", ignoreCase = true) &&
                TrustedGitHubUrlValidator.isTrustedApkDownloadUrl(url)
        } ?: return null

        val apkUrl = (apkAsset["browser_download_url"] as? String).orEmpty().trim()
        val assetDigest = (apkAsset["digest"] as? String).orEmpty().removePrefix("sha256:").trim()
        val sha256 = if (TrustedGitHubUrlValidator.isValidSha256Hex(assetDigest)) {
            assetDigest.lowercase()
        } else {
            ""
        }

        val parsedVersionCode = extractVersionCodeHint(body)
        return UpdateManifest(
            versionCode = parsedVersionCode,
            versionName = normalizedVersion,
            apkUrl = apkUrl,
            releaseNotes = body.ifBlank { releaseName.ifBlank { "New GitHub release $normalizedVersion" } },
            sha256 = sha256
        )
    }

    fun extractManifestAssetUrlFromReleaseJson(json: String): String? {
        val root = SimpleJsonParser(json).parseObject()
        val isDraft = root["draft"] as? Boolean ?: false
        val isPrerelease = root["prerelease"] as? Boolean ?: false
        if (isDraft || isPrerelease) return null

        val assets = (root["assets"] as? List<*>)?.mapNotNull { it as? Map<*, *> }.orEmpty()
        val manifestAsset = assets.firstOrNull { asset ->
            val name = (asset["name"] as? String).orEmpty()
            val url = (asset["browser_download_url"] as? String).orEmpty()
            name.equals("version.json", ignoreCase = true) &&
                TrustedGitHubUrlValidator.isTrustedGitHubUrl(url)
        } ?: return null
        return (manifestAsset["browser_download_url"] as? String)?.trim()
    }

    private fun extractVersionCodeHint(releaseBody: String): Long {
        if (releaseBody.isBlank()) return 0L
        val match = Regex("""(?i)\bversionCode\s*[:=]\s*(\d+)\b""").find(releaseBody)
        return match?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
    }
}

/**
 * Pure Kotlin RFC-8259 JSON parser (avoids Android org.json stub failures in local JVM unit tests).
 */
internal class SimpleJsonParser(private val input: String) {
    private var index = 0

    fun parseObject(): Map<String, Any?> {
        skipWhitespace()
        val result = parseObjectInternal()
        skipWhitespace()
        return result
    }

    private fun parseValue(): Any? {
        skipWhitespace()
        if (index >= input.length) throw IllegalArgumentException("Unexpected end of JSON")
        return when (val ch = input[index]) {
            '{' -> parseObjectInternal()
            '[' -> parseArrayInternal()
            '"' -> parseString()
            't' -> parseLiteral("true", true)
            'f' -> parseLiteral("false", false)
            'n' -> parseLiteral("null", null)
            '-', in '0'..'9' -> parseNumber()
            else -> throw IllegalArgumentException("Unexpected JSON token '$ch' at $index")
        }
    }

    private fun parseObjectInternal(): Map<String, Any?> {
        expect('{')
        val map = linkedMapOf<String, Any?>()
        skipWhitespace()
        if (peek('}')) {
            index++
            return map
        }
        while (true) {
            skipWhitespace()
            if (!peek('"')) throw IllegalArgumentException("Expected object key at $index")
            val key = parseString()
            skipWhitespace()
            expect(':')
            val value = parseValue()
            map[key] = value
            skipWhitespace()
            when {
                peek(',') -> index++
                peek('}') -> {
                    index++
                    return map
                }
                else -> throw IllegalArgumentException("Expected ',' or '}' in JSON object at $index")
            }
        }
    }

    private fun parseArrayInternal(): List<Any?> {
        expect('[')
        val list = mutableListOf<Any?>()
        skipWhitespace()
        if (peek(']')) {
            index++
            return list
        }
        while (true) {
            list += parseValue()
            skipWhitespace()
            when {
                peek(',') -> index++
                peek(']') -> {
                    index++
                    return list
                }
                else -> throw IllegalArgumentException("Expected ',' or ']' in JSON array at $index")
            }
        }
    }

    private fun parseString(): String {
        expect('"')
        val sb = StringBuilder()
        while (index < input.length) {
            val ch = input[index++]
            when (ch) {
                '"' -> return sb.toString()
                '\\' -> {
                    if (index >= input.length) throw IllegalArgumentException("Unterminated JSON escape")
                    when (val esc = input[index++]) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (index + 4 > input.length) throw IllegalArgumentException("Invalid unicode escape")
                            val hex = input.substring(index, index + 4)
                            sb.append(hex.toInt(16).toChar())
                            index += 4
                        }
                        else -> throw IllegalArgumentException("Invalid JSON escape \\$esc")
                    }
                }
                else -> sb.append(ch)
            }
        }
        throw IllegalArgumentException("Unterminated JSON string")
    }

    private fun parseNumber(): Number {
        val start = index
        if (peek('-')) index++
        while (index < input.length && input[index].isDigit()) index++
        var isFloat = false
        if (peek('.')) {
            isFloat = true
            index++
            while (index < input.length && input[index].isDigit()) index++
        }
        if (peek('e') || peek('E')) {
            isFloat = true
            index++
            if (peek('+') || peek('-')) index++
            while (index < input.length && input[index].isDigit()) index++
        }
        val token = input.substring(start, index)
        return if (isFloat) {
            token.toDoubleOrNull() ?: throw IllegalArgumentException("Invalid JSON number: $token")
        } else {
            token.toLongOrNull()
                ?: token.toDoubleOrNull()
                ?: throw IllegalArgumentException("Invalid JSON number: $token")
        }
    }

    private fun <T> parseLiteral(expected: String, value: T): T {
        if (!input.startsWith(expected, startIndex = index)) {
            throw IllegalArgumentException("Expected '$expected' at $index")
        }
        index += expected.length
        return value
    }

    private fun skipWhitespace() {
        while (index < input.length && input[index].isWhitespace()) {
            index++
        }
    }

    private fun expect(ch: Char) {
        if (index >= input.length || input[index] != ch) {
            throw IllegalArgumentException("Expected '$ch' at $index")
        }
        index++
    }

    private fun peek(ch: Char): Boolean = index < input.length && input[index] == ch
}
