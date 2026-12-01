package org.modafox.browser.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Proper Incognito / Private Browsing vector icon (classic spy hat & glasses silhouette).
 */
val IncognitoIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Incognito",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // Spy fedora hat crown
        path(fill = SolidColor(Color.Black)) {
            moveTo(17.1f, 10.5f)
            lineTo(15.6f, 5.2f)
            curveTo(15.35f, 4.35f, 14.48f, 3.88f, 13.65f, 4.15f)
            lineTo(12f, 4.7f)
            lineTo(10.35f, 4.15f)
            curveTo(9.52f, 3.88f, 8.65f, 4.35f, 8.4f, 5.2f)
            lineTo(6.9f, 10.5f)
            close()
        }
        // Hat brim
        path(fill = SolidColor(Color.Black)) {
            moveTo(2f, 11.5f)
            horizontalLineTo(22f)
            verticalLineTo(13.2f)
            horizontalLineTo(2f)
            close()
        }
        // Left & right incognito glasses lenses + bridge
        path(fill = SolidColor(Color.Black)) {
            // Left lens outer circle (cx=7.5, cy=17.5, r=3.3)
            moveTo(7.5f, 14.2f)
            curveTo(5.68f, 14.2f, 4.2f, 15.68f, 4.2f, 17.5f)
            curveTo(4.2f, 19.32f, 5.68f, 20.8f, 7.5f, 20.8f)
            curveTo(9.18f, 20.8f, 10.56f, 19.54f, 10.77f, 17.92f)
            curveTo(11.12f, 17.64f, 11.55f, 17.5f, 12f, 17.5f)
            curveTo(12.45f, 17.5f, 12.88f, 17.64f, 13.23f, 17.92f)
            curveTo(13.44f, 19.54f, 14.82f, 20.8f, 16.5f, 20.8f)
            curveTo(18.32f, 20.8f, 19.8f, 19.32f, 19.8f, 17.5f)
            curveTo(19.8f, 15.68f, 18.32f, 14.2f, 16.5f, 14.2f)
            curveTo(14.85f, 14.2f, 13.49f, 15.42f, 13.25f, 17.0f)
            curveTo(12.87f, 16.72f, 12.45f, 16.56f, 12f, 16.56f)
            curveTo(11.55f, 16.56f, 11.13f, 16.72f, 10.75f, 17.0f)
            curveTo(10.51f, 15.42f, 9.15f, 14.2f, 7.5f, 14.2f)
            close()
            // Left inner cutout (r=1.8)
            moveTo(7.5f, 19.3f)
            curveTo(6.51f, 19.3f, 5.7f, 18.49f, 5.7f, 17.5f)
            curveTo(5.7f, 16.51f, 6.51f, 15.7f, 7.5f, 15.7f)
            curveTo(8.49f, 15.7f, 9.3f, 16.51f, 9.3f, 17.5f)
            curveTo(9.3f, 18.49f, 8.49f, 19.3f, 7.5f, 19.3f)
            close()
            // Right inner cutout (r=1.8)
            moveTo(16.5f, 19.3f)
            curveTo(15.51f, 19.3f, 14.7f, 18.49f, 14.7f, 17.5f)
            curveTo(14.7f, 16.51f, 15.51f, 15.7f, 16.5f, 15.7f)
            curveTo(17.49f, 15.7f, 18.3f, 16.51f, 18.3f, 17.5f)
            curveTo(18.3f, 18.49f, 17.49f, 19.3f, 16.5f, 19.3f)
            close()
        }
    }.build()
}
