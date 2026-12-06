package com.seemsfunny.applications.feature.adeies

import android.content.Context
import androidx.compose.runtime.Composable
import gr.seemsfunny.activitybridge.WorkDirectoryScreen

@Composable
fun AdeiesFeatureScreen(context: Context, onBack: () -> Unit, onLogout: () -> Unit) {
    WorkDirectoryScreen(context = context, mode = "leaves", onBack = onBack, onLogout = onLogout)
}
