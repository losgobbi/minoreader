package org.dev.minoreader.ui

import androidx.compose.runtime.Composable

/**
 * Intercepts the system back gesture/button so navigation stays within the app's own stack.
 * Android delegates to activity-compose's BackHandler; desktop has no system back (no-op).
 */
@Composable
expect fun SystemBackHandler(enabled: Boolean, onBack: () -> Unit)
