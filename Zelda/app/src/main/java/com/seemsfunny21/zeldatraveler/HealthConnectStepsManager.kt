package com.seemsfunny21.zeldatraveler

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.LocalDate
import java.time.ZoneId

class HealthConnectStepsManager(private val context: Context) {
    companion object { const val PROVIDER_PACKAGE = "com.google.android.apps.healthdata" }
    fun availability(): Int = HealthConnectClient.getSdkStatus(context, PROVIDER_PACKAGE)
    suspend fun hasReadPermission(): Boolean {
        if (availability() != HealthConnectClient.SDK_AVAILABLE) return false
        val client = HealthConnectClient.getOrCreate(context)
        return client.permissionController.getGrantedPermissions()
            .contains(HealthPermission.getReadPermission(StepsRecord::class))
    }
    fun requestablePermissions(): Set<String> =
        setOf(HealthPermission.getReadPermission(StepsRecord::class))
    suspend fun readTodaySteps(): Long {
        check(availability() == HealthConnectClient.SDK_AVAILABLE) {
            "Το Health Connect δεν είναι διαθέσιμο στη συσκευή."
        }
        val client = HealthConnectClient.getOrCreate(context)
        val permission = HealthPermission.getReadPermission(StepsRecord::class)
        check(client.permissionController.getGrantedPermissions().contains(permission)) {
            "Δεν έχει δοθεί άδεια ανάγνωσης βημάτων."
        }
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val start = today.atStartOfDay(zone).toInstant()
        val end = today.plusDays(1).atStartOfDay(zone).toInstant()
        val response = client.aggregate(AggregateRequest(
            metrics = setOf(StepsRecord.COUNT_TOTAL),
            timeRangeFilter = TimeRangeFilter.between(start, end)
        ))
        return response[StepsRecord.COUNT_TOTAL] ?: 0L
    }
}
