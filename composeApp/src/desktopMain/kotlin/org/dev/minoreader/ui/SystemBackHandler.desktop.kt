package org.dev.minoreader.ui

import androidx.compose.runtime.Composable

@Composable
actual fun SystemBackHandler(enabled: Boolean, onBack: () -> Unit) {
    // Desktop has no system back gesture; navigation is via on-screen controls.
}
