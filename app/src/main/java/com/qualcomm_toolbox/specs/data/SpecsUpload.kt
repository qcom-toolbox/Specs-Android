package com.qualcomm_toolbox.specs.data

import android.content.Context
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * Android port of the desktop Specs "Validate" feature (Upload.java in qcom-toolbox/specs).
 *
 * The payload uses exactly the same fields, in the same order and with the same units, as the
 * desktop app so a receiver built for Specs accepts Android devices without changes:
 *
 * {"os", "version", "cpu", "cores", "threads", "gpu", "vram", "ram", "owner", "denomination", "device"}
 *
 * Values are cleaned the same way Specs does it ("-" becomes a space, parentheses and clock
 * speeds are removed from the CPU name, parentheses are removed from the GPU name).
 */
class SpecsUpload(private val context: Context, private val hardware: HardwareProvider) {

    data class Payload(
        val os: String,
        val version: String,
        val cpu: String,
        val cores: String,
        val threads: String,
        val gpu: String,
        val vram: String,
        val ram: String,
        val owner: String,
        val denomination: String,
        val device: String,
    ) {
        /** Same layout as the String.format template in Upload.java. */
        fun toJson(): String = buildString {
            append("{")
            append(listOf(
                "os" to os,
                "version" to version,
                "cpu" to cpu,
                "cores" to cores,
                "threads" to threads,
                "gpu" to gpu,
                "vram" to vram,
                "ram" to ram,
                "owner" to owner,
                "denomination" to denomination,
                "device" to device,
            ).joinToString(", ") { (k, v) -> "\"$k\": \"${escape(v)}\"" })
            append("}")
        }
    }

    fun buildPayload(owner: String, denomination: String): Payload {
        val threads = Runtime.getRuntime().availableProcessors().coerceAtLeast(hardware.getCoreFrequencies().size)
        return Payload(
            os = cleanOsName("Android"),
            version = cleanOsVersion(Build.VERSION.RELEASE ?: ""),
            cpu = cleanCpuName(hardware.getSocName()),
            // ARM cores have no SMT: physical cores == logical threads.
            cores = threads.toString(),
            threads = threads.toString(),
            gpu = cleanGpuName(hardware.getGpuName()),
            // Mobile GPUs share system memory and have no dedicated VRAM.
            vram = "0",
            ram = hardware.getRamSizeMb().toString(),
            owner = owner.trim(),
            denomination = denomination.trim().ifEmpty { "Unnamed" },
            device = "mobile",
        )
    }

    /** POST the JSON to [siteUrl]. Returns the HTTP status code. Throws on network errors. */
    suspend fun send(siteUrl: String, json: String): Int = withContext(Dispatchers.IO) {
        val connection = URL(siteUrl.trim()).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.connectTimeout = 15_000
            connection.readTimeout = 15_000
            connection.setRequestProperty("Content-Type", "application/json")
            connection.outputStream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
            connection.responseCode
        } finally {
            connection.disconnect()
        }
    }

    suspend fun save(uri: Uri, json: String) = withContext(Dispatchers.IO) {
        context.contentResolver.openOutputStream(uri, "wt")?.use {
            it.write(json.toByteArray(Charsets.UTF_8))
        } ?: error("Cannot open the destination file")
    }

    companion object {
        /** Same rule as Upload.java: every non alphanumeric character becomes "_". */
        fun suggestedFileName(denomination: String): String =
            "Specs_" + denomination.trim().ifEmpty { "Unnamed" }.replace(Regex("[^a-zA-Z0-9]"), "_") + ".json"

        fun cleanOsName(name: String) = name.replace("-", " ")

        fun cleanOsVersion(version: String) = version.replace("-", " ")

        /** Mirrors Specs.getCpuName() post-processing. */
        fun cleanCpuName(name: String): String = name
            .replace(Regex("\\(.*?\\)"), "")
            .replace("-", " ")
            .replace(Regex("(?i)@?\\s*\\d+(\\.\\d+)?\\s*ghz"), "")
            .replace(Regex("(?i)\\b\\d{1,2}(st|nd|rd|th)\\s+gen\\b"), "")
            .replace(Regex("\\s+"), " ")
            .trim()

        /** Mirrors Specs.getGpuName(): "Adreno (TM) 740" -> "Adreno 740". */
        fun cleanGpuName(name: String): String = name
            .replace(Regex("\\(.*?\\)"), "")
            .replace(Regex("\\s+"), " ")
            .trim()

        private fun escape(value: String): String = buildString {
            for (c in value) when (c) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (c < ' ') append(String.format("\\u%04x", c.code)) else append(c)
            }
        }
    }
}
