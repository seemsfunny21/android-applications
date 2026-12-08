package com.seemsfunny.applications.feature.activity

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import android.util.Base64
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.*
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.time.Duration
import java.time.Instant
import java.time.Period
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

object HealthReader {
    val types = setOf(
        StepsRecord::class,
        HeartRateRecord::class,
        RestingHeartRateRecord::class,
        OxygenSaturationRecord::class,
        SleepSessionRecord::class,
        ActiveCaloriesBurnedRecord::class,
        TotalCaloriesBurnedRecord::class,
        BloodPressureRecord::class,
        BodyTemperatureRecord::class,
        WeightRecord::class,
        RespiratoryRateRecord::class,
        Vo2MaxRecord::class,
        BasalMetabolicRateRecord::class,
        BodyFatRecord::class,
        FloorsClimbedRecord::class,
        ElevationGainedRecord::class,
        HeartRateVariabilityRmssdRecord::class,
        HeightRecord::class,
        CyclingPedalingCadenceRecord::class,
        PowerRecord::class,
        SpeedRecord::class,
        StepsCadenceRecord::class,
        ExerciseSessionRecord::class,
        DistanceRecord::class
    )
    val permissions = types.map { HealthPermission.getReadPermission(it) }.toSet()

    private suspend inline fun <reified T : Record> read(
        client: HealthConnectClient,
        filter: TimeRangeFilter,
        crossinline consume: (T) -> Unit
    ) {
        var pageToken: String? = null
        do {
            val result = client.readRecords(
                ReadRecordsRequest(
                    recordType = T::class,
                    timeRangeFilter = filter,
                    pageToken = pageToken
                )
            )
            result.records.forEach { consume(it) }
            val next = result.pageToken?.takeIf { it.isNotBlank() }
            check(next == null || next != pageToken) { "Repeated Health Connect page token" }
            pageToken = next
        } while (pageToken != null)
    }

    suspend fun collect(client: HealthConnectClient, days: Long): JSONArray {
        require(days in 1..60)
        val granted = client.permissionController.getGrantedPermissions()
        require(granted.intersect(permissions).isNotEmpty()) {
            "Δώσε πρώτα άδεια ανάγνωσης δεδομένων στο Health Connect."
        }
        val end = Instant.now()
        val filter = TimeRangeFilter.between(end.minus(Duration.ofDays(days)), end)
        val result = JSONArray()
        fun add(
            record: Record,
            type: String,
            start: Instant,
            finish: Instant,
            value: Double,
            suffix: String = ""
        ) {
            val source = "Health Connect/" + record.metadata.dataOrigin.packageName
            result.put(
                JSONObject()
                    .put("source", source)
                    .put("type", type)
                    .put("start", start.toString())
                    .put("end", finish.toString())
                    .put("value", value)
                    .put("id", record.metadata.id + suffix)
            )
        }

        if (HealthPermission.getReadPermission(StepsRecord::class) in granted) {
            read<StepsRecord>(client, filter) {
                add(it, "steps", it.startTime, it.endTime, it.count.toDouble())
            }
        }
        if (HealthPermission.getReadPermission(HeartRateRecord::class) in granted) {
            read<HeartRateRecord>(client, filter) { record ->
                record.samples.forEachIndexed { index, sample ->
                    add(
                        record, "heart_rate", sample.time, sample.time,
                        sample.beatsPerMinute.toDouble(), ":$index"
                    )
                }
            }
        }
        if (HealthPermission.getReadPermission(RestingHeartRateRecord::class) in granted) {
            read<RestingHeartRateRecord>(client, filter) {
                add(it, "resting_heart_rate", it.time, it.time, it.beatsPerMinute.toDouble())
            }
        }
        if (HealthPermission.getReadPermission(OxygenSaturationRecord::class) in granted) {
            read<OxygenSaturationRecord>(client, filter) {
                add(it, "spo2", it.time, it.time, it.percentage.value.toDouble())
            }
        }
        if (HealthPermission.getReadPermission(SleepSessionRecord::class) in granted) {
            read<SleepSessionRecord>(client, filter) { session ->
                add(
                    session, "sleep", session.startTime, session.endTime,
                    Duration.between(session.startTime, session.endTime).toMillis() / 60000.0
                )
                session.stages.forEachIndexed { index, stage ->
                    val stageName = when (stage.stage) {
                        SleepSessionRecord.STAGE_TYPE_AWAKE -> "awake"
                        SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED -> "awake_in_bed"
                        SleepSessionRecord.STAGE_TYPE_OUT_OF_BED -> "out_of_bed"
                        SleepSessionRecord.STAGE_TYPE_SLEEPING -> "sleeping"
                        SleepSessionRecord.STAGE_TYPE_LIGHT -> "light"
                        SleepSessionRecord.STAGE_TYPE_DEEP -> "deep"
                        SleepSessionRecord.STAGE_TYPE_REM -> "rem"
                        else -> "unknown"
                    }
                    add(
                        session, "sleep_stage_$stageName", stage.startTime, stage.endTime,
                        Duration.between(stage.startTime, stage.endTime).toMillis() / 60000.0,
                        ":stage:$index"
                    )
                }
            }
        }
        if (HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class) in granted) {
            read<ActiveCaloriesBurnedRecord>(client, filter) {
                add(it, "active_calories", it.startTime, it.endTime, it.energy.inKilocalories)
            }
        }
        if (HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class) in granted) {
            read<TotalCaloriesBurnedRecord>(client, filter) {
                add(it, "total_calories", it.startTime, it.endTime, it.energy.inKilocalories)
            }
        }
        if (HealthPermission.getReadPermission(BloodPressureRecord::class) in granted) {
            read<BloodPressureRecord>(client, filter) {
                add(it, "blood_pressure_systolic", it.time, it.time, it.systolic.inMillimetersOfMercury, ":systolic")
                add(it, "blood_pressure_diastolic", it.time, it.time, it.diastolic.inMillimetersOfMercury, ":diastolic")
            }
        }
        if (HealthPermission.getReadPermission(BodyTemperatureRecord::class) in granted) {
            read<BodyTemperatureRecord>(client, filter) {
                add(it, "body_temperature", it.time, it.time, it.temperature.inCelsius)
            }
        }
        if (HealthPermission.getReadPermission(WeightRecord::class) in granted) {
            read<WeightRecord>(client, filter) {
                add(it, "weight", it.time, it.time, it.weight.inKilograms)
            }
        }
        if (HealthPermission.getReadPermission(RespiratoryRateRecord::class) in granted) {
            read<RespiratoryRateRecord>(client, filter) {
                add(it, "respiratory_rate", it.time, it.time, it.rate)
            }
        }
        if (HealthPermission.getReadPermission(Vo2MaxRecord::class) in granted) {
            read<Vo2MaxRecord>(client, filter) {
                add(it, "vo2_max", it.time, it.time, it.vo2MillilitersPerMinuteKilogram)
            }
        }
        if (HealthPermission.getReadPermission(BasalMetabolicRateRecord::class) in granted) {
            read<BasalMetabolicRateRecord>(client, filter) {
                add(it, "basal_metabolic_rate", it.time, it.time, it.basalMetabolicRate.inKilocaloriesPerDay)
            }
        }
        if (HealthPermission.getReadPermission(BodyFatRecord::class) in granted) {
            read<BodyFatRecord>(client, filter) {
                add(it, "body_fat", it.time, it.time, it.percentage.value)
            }
        }
        if (HealthPermission.getReadPermission(FloorsClimbedRecord::class) in granted) {
            read<FloorsClimbedRecord>(client, filter) {
                add(it, "floors_climbed", it.startTime, it.endTime, it.floors)
            }
        }
        if (HealthPermission.getReadPermission(ElevationGainedRecord::class) in granted) {
            read<ElevationGainedRecord>(client, filter) {
                add(it, "elevation_gained", it.startTime, it.endTime, it.elevation.inMeters)
            }
        }
        if (HealthPermission.getReadPermission(HeartRateVariabilityRmssdRecord::class) in granted) {
            read<HeartRateVariabilityRmssdRecord>(client, filter) {
                add(it, "heart_rate_variability", it.time, it.time, it.heartRateVariabilityMillis)
            }
        }
        if (HealthPermission.getReadPermission(HeightRecord::class) in granted) {
            read<HeightRecord>(client, filter) {
                add(it, "height", it.time, it.time, it.height.inMeters)
            }
        }
        if (HealthPermission.getReadPermission(CyclingPedalingCadenceRecord::class) in granted) {
            read<CyclingPedalingCadenceRecord>(client, filter) { record ->
                record.samples.forEachIndexed { index, sample ->
                    add(record, "cycling_cadence", sample.time, sample.time, sample.revolutionsPerMinute, ":$index")
                }
            }
        }
        if (HealthPermission.getReadPermission(PowerRecord::class) in granted) {
            read<PowerRecord>(client, filter) { record ->
                record.samples.forEachIndexed { index, sample ->
                    add(record, "cycling_power", sample.time, sample.time, sample.power.inWatts, ":$index")
                }
            }
        }
        if (HealthPermission.getReadPermission(SpeedRecord::class) in granted) {
            read<SpeedRecord>(client, filter) { record ->
                record.samples.forEachIndexed { index, sample ->
                    add(record, "activity_speed", sample.time, sample.time, sample.speed.inMetersPerSecond, ":$index")
                }
            }
        }
        if (HealthPermission.getReadPermission(StepsCadenceRecord::class) in granted) {
            read<StepsCadenceRecord>(client, filter) { record ->
                record.samples.forEachIndexed { index, sample ->
                    add(record, "steps_cadence", sample.time, sample.time, sample.rate, ":$index")
                }
            }
        }

        // Only sessions explicitly classified as biking are imported as cycling.
        // Walking/running records and GPS routes are never converted or requested.
        val rides = mutableListOf<ExerciseSessionRecord>()
        if (HealthPermission.getReadPermission(ExerciseSessionRecord::class) in granted) {
            read<ExerciseSessionRecord>(client, filter) { session ->
                if (session.exerciseType == ExerciseSessionRecord.EXERCISE_TYPE_BIKING) {
                    rides.add(session)
                }
            }
        }
        if (rides.isNotEmpty() &&
            HealthPermission.getReadPermission(DistanceRecord::class) in granted
        ) {
            val distances = mutableListOf<DistanceRecord>()
            read<DistanceRecord>(client, filter) { distances.add(it) }
            rides.forEach { session ->
                val packageName = session.metadata.dataOrigin.packageName
                val meters = distances.asSequence()
                    .filter {
                        it.metadata.dataOrigin.packageName == packageName &&
                            it.startTime >= session.startTime &&
                            it.endTime <= session.endTime
                    }
                    .sumOf { it.distance.inMeters }
                result.put(
                    JSONObject()
                        .put("source", "Health Connect/$packageName")
                        .put("type", "cycling_distance")
                        .put("start", session.startTime.toString())
                        .put("end", session.endTime.toString())
                        .put("value", meters / 1000.0)
                        .put("id", "ride:" + session.metadata.id)
                )
            }
        }
        require(result.length() <= 250000) { "Το ιστορικό είναι μεγαλύτερο από το επιτρεπόμενο όριο." }
        return result
    }
}

/**
 * Local-only health history. The JSON snapshot is encrypted with an AES-GCM
 * key that never leaves Android Keystore.
 */
object PrivateStore {
    private const val KEY_ALIAS = "seemsfunny.activity.history.v1"
    private const val PREFS = "activity-sync-control"
    private fun file(context: Context) =
        AtomicFile(File(context.filesDir, "activity-private-v1.enc"))
    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    private fun encrypt(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        return cipher.iv + cipher.doFinal(plain)
    }

    private fun decrypt(packed: ByteArray): ByteArray {
        require(packed.size > 12) { "Το τοπικό αρχείο ιστορικού δεν είναι έγκυρο." }
        val iv = packed.copyOfRange(0, 12)
        val payload = packed.copyOfRange(12, packed.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
        return cipher.doFinal(payload)
    }

    @Synchronized
    fun generation(context: Context): Long = prefs(context).getLong("generation", 0L)

    @Synchronized
    fun enabled(context: Context): Boolean = prefs(context).getBoolean("enabled", false)

    @Synchronized
    fun setEnabled(context: Context, value: Boolean) {
        val p = prefs(context)
        check(
            p.edit()
                .putBoolean("enabled", value)
                .putLong("generation", generation(context) + 1)
                .commit()
        )
    }

    @Synchronized
    fun snapshot(context: Context): JSONObject {
        val f = file(context)
        return if (f.baseFile.exists() || File(f.baseFile.path + ".bak").exists()) {
            val encrypted = f.openRead().use { it.readBytes() }
            JSONObject(String(decrypt(encrypted), Charsets.UTF_8))
        } else {
            JSONObject().put("version", 1).put("records", JSONArray())
        }
    }

    @Synchronized
    fun merge(
        context: Context,
        incoming: JSONArray,
        expectedGeneration: Long,
        background: Boolean = false
    ): JSONObject {
        check(generation(context) == expectedGeneration &&
            (!background || enabled(context))) {
            "Ο συγχρονισμός ακυρώθηκε ή το ιστορικό διαγράφηκε."
        }
        val existing = snapshot(context).getJSONArray("records")
        val merged = LinkedHashMap<String, JSONObject>()
        fun keyOf(row: JSONObject) =
            JSONArray().put(row.getString("source"))
                .put(row.getString("type"))
                .put(row.getString("id")).toString()
        for (array in listOf(existing, incoming)) {
            for (index in 0 until array.length()) {
                val row = array.getJSONObject(index)
                merged[keyOf(row)] = row
            }
        }
        require(merged.size <= 250000)
        val rows = JSONArray()
        merged.values.forEach { rows.put(it) }
        val result = JSONObject()
            .put("version", 1)
            .put("records", rows)
            .put("lastSync", Instant.now().toString())
        val atomic = file(context)
        val stream = atomic.startWrite()
        try {
            stream.write(encrypt(result.toString().toByteArray(Charsets.UTF_8)))
            atomic.finishWrite(stream)
        } catch (error: Exception) {
            atomic.failWrite(stream)
            throw error
        }
        return result
    }

    @Synchronized
    fun clear(context: Context) {
        setEnabled(context, false)
        file(context).delete()
    }
}

class ActivitySyncWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        return try {
            if (HealthConnectClient.getSdkStatus(applicationContext) !=
                HealthConnectClient.SDK_AVAILABLE
            ) return Result.failure()
            if (!PrivateStore.enabled(applicationContext)) return Result.success()

            val client = HealthConnectClient.getOrCreate(applicationContext)
            val granted = client.permissionController.getGrantedPermissions()
            if ("android.permission.health.READ_HEALTH_DATA_IN_BACKGROUND" !in granted) {
                return Result.success()
            }
            val generation = PrivateStore.generation(applicationContext)
            val records = HealthReader.collect(client, 30)
            PrivateStore.merge(applicationContext, records, generation, background = true)
            if (ActivityCloud.hasToken(applicationContext)) {
                ActivityCloud.syncDailySteps(applicationContext, client, 30)
            }
            if (ActivityCloud.hasZeldaToken(applicationContext)) {
                ActivityCloud.syncZeldaDailySteps(applicationContext, client, 30)
            }
            Result.success()
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (security: SecurityException) {
            Result.failure()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}

object ActivityBackgroundSync {
    private const val WORK_NAME = "activity-night-sync"

    fun schedule(context: Context) {
        val now = ZonedDateTime.now(ZoneId.of("Europe/Athens"))
        var next = now.toLocalDate().atTime(22, 0).atZone(now.zone)
        if (!next.isAfter(now)) next = next.plusDays(1)
        val delay = Duration.between(now, next).toMillis()
        val work = androidx.work.PeriodicWorkRequestBuilder<ActivitySyncWorker>(
            24, java.util.concurrent.TimeUnit.HOURS
        ).setInitialDelay(delay, java.util.concurrent.TimeUnit.MILLISECONDS).build()
        PrivateStore.setEnabled(context, true)
        androidx.work.WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            androidx.work.ExistingPeriodicWorkPolicy.UPDATE,
            work
        )
    }

    fun cancel(context: Context) {
        PrivateStore.setEnabled(context, false)
        androidx.work.WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }
}
