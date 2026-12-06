package com.seemsfunny.applications.feature.staff

import android.content.Context
import androidx.compose.runtime.Composable
import gr.seemsfunny.activitybridge.WorkDirectoryScreen

@Composable
fun StaffFeatureScreen(context: Context, onBack: () -> Unit, onLogout: () -> Unit) {
    WorkDirectoryScreen(context = context, mode = "staff", onBack = onBack, onLogout = onLogout)
}
