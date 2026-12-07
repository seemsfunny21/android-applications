package com.seemsfunny.applications.feature.voltes

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.roundToInt

internal data class VoltesStravaMetrics(
    val distanceKm: Double? = null,
    val averageSpeed: Double? = null,
    val elevationGain: Int? = null,
    val movingMinutes: Int? = null
)

internal suspend fun readVoltesStravaMetrics(context: Context, uri: Uri): VoltesStravaMetrics {
    val imageSize = context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
    require(imageSize <= 10_000_000L || imageSize < 0L) { "Επίλεξε εικόνα Strava έως 10 MB." }
    val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    return try {
        val image = InputImage.fromFilePath(context, uri)
        val text = recognizer.process(image).awaitResult().text
        parseVoltesStravaMetrics(text)
    } finally {
        recognizer.close()
    }
}

internal fun parseVoltesStravaMetrics(text: String): VoltesStravaMetrics {
    fun decimal(value: String): Double? = value.replace(",", ".").toDoubleOrNull()
    fun valid(value: Double?, min: Double, max: Double): Double? =
        value?.takeIf { it.isFinite() && it >= min && it <= max }

    val speed = Regex("""(\d{1,3}(?:[.,]\d{1,2})?)\s*k\s*m\s*/\s*h""", RegexOption.IGNORE_CASE)
        .findAll(text).lastOrNull()?.groupValues?.getOrNull(1)?.let(::decimal)
    val distance = Regex("""(\d{1,4}(?:[.,]\d{1,2})?)\s*k\s*m(?!\s*/\s*h)""", RegexOption.IGNORE_CASE)
        .findAll(text).lastOrNull()?.groupValues?.getOrNull(1)?.let(::decimal)
    val elevation = Regex("""\b(\d{1,5}(?:[.,]\d{1,2})?)\s*m\b(?!\s*/\s*s)""", RegexOption.IGNORE_CASE)
        .findAll(text).lastOrNull()?.groupValues?.getOrNull(1)?.let(::decimal)?.roundToInt()
    val time = Regex("""\b(\d{1,3}):([0-5]\d)(?::([0-5]\d))?\b""")
        .find(text)
    val minutes = time?.let {
        val hours = it.groupValues[1].toIntOrNull() ?: 0
        val mins = it.groupValues[2].toIntOrNull() ?: 0
        val seconds = it.groupValues.getOrNull(3)?.toIntOrNull() ?: 0
        hours * 60 + mins + if (seconds >= 30) 1 else 0
    }

    return VoltesStravaMetrics(
        distanceKm = valid(distance, 0.1, 1000.0),
        averageSpeed = valid(speed, 1.0, 100.0),
        elevationGain = elevation?.takeIf { it in 0..50000 },
        movingMinutes = minutes?.takeIf { it in 1..59999 }
    )
}

private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { value -> if (continuation.isActive) continuation.resume(value) }
    addOnFailureListener { error -> if (continuation.isActive) continuation.resumeWithException(error) }
    addOnCanceledListener { continuation.cancel() }
}
