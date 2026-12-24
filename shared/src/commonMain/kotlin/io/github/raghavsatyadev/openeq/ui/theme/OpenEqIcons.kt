package io.github.raghavsatyadev.openeq.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Lightweight 24dp Material Rounded vector glyphs (zero material-icons-extended bloat). */
object OpenEqIcons {
  val GraphicEq by lazy { icon("GraphicEq") {
    moveTo(7f, 18f); horizontalLineTo(9f); verticalLineTo(6f); horizontalLineTo(7f); close()
    moveTo(11f, 22f); horizontalLineTo(13f); verticalLineTo(2f); horizontalLineTo(11f); close()
    moveTo(3f, 14f); horizontalLineTo(5f); verticalLineTo(10f); horizontalLineTo(3f); close()
    moveTo(15f, 18f); horizontalLineTo(17f); verticalLineTo(6f); horizontalLineTo(15f); close()
    moveTo(19f, 14f); horizontalLineTo(21f); verticalLineTo(10f); horizontalLineTo(19f); close()
  } }

  val Tune by lazy { strokeIcon("Tune") {
    moveTo(4f, 6f); horizontalLineTo(10f); moveTo(14f, 6f); horizontalLineTo(20f)
    moveTo(12f, 4f); verticalLineTo(8f)
    moveTo(4f, 12f); horizontalLineTo(14f); moveTo(18f, 12f); horizontalLineTo(20f)
    moveTo(16f, 10f); verticalLineTo(14f)
    moveTo(4f, 18f); horizontalLineTo(6f); moveTo(10f, 18f); horizontalLineTo(20f)
    moveTo(8f, 16f); verticalLineTo(20f)
  } }

  val Usb by lazy { icon("Usb") {
    moveTo(15f, 7f); verticalLineTo(11f); horizontalLineTo(16f); verticalLineTo(13f); horizontalLineTo(13f)
    verticalLineTo(5f); horizontalLineTo(15f); lineTo(12f, 1f); lineTo(9f, 5f); horizontalLineTo(11f)
    verticalLineTo(13f); horizontalLineTo(8f); verticalLineTo(10.93f); lineTo(9f, 9f); lineTo(7f, 7f)
    lineTo(5f, 9f); lineTo(6f, 10.93f); verticalLineTo(13f); curveTo(6f, 14.1f, 6.9f, 15f, 8f, 15f)
    horizontalLineTo(11f); verticalLineTo(18.05f); curveTo(10.29f, 18.42f, 9.8f, 19.15f, 9.8f, 20f)
    curveTo(9.8f, 21.21f, 10.79f, 22.2f, 12f, 22.2f); curveTo(13.21f, 22.2f, 14.2f, 21.21f, 14.2f, 20f)
    curveTo(14.2f, 19.15f, 13.71f, 18.42f, 13f, 18.05f); verticalLineTo(15f); horizontalLineTo(16f)
    curveTo(17.1f, 15f, 18f, 14.1f, 18f, 13f); verticalLineTo(11f); horizontalLineTo(19f); verticalLineTo(7f); close()
  } }

  val Library by lazy { icon("Library") {
    moveTo(4f, 6f); horizontalLineTo(2f); verticalLineTo(20f); curveTo(2f, 21.1f, 2.9f, 22f, 4f, 22f)
    horizontalLineTo(18f); verticalLineTo(20f); horizontalLineTo(4f); close()
    moveTo(20f, 2f); horizontalLineTo(8f); curveTo(6.9f, 2f, 6f, 2.9f, 6f, 4f); verticalLineTo(16f)
    curveTo(6f, 17.1f, 6.9f, 18f, 8f, 18f); horizontalLineTo(20f); curveTo(21.1f, 18f, 22f, 17.1f, 22f, 16f)
    verticalLineTo(4f); curveTo(22f, 2.9f, 21.1f, 2f, 20f, 2f); close()
    moveTo(18f, 7f); horizontalLineTo(15f); verticalLineTo(12.5f); curveTo(15f, 13.88f, 13.88f, 15f, 12.5f, 15f)
    curveTo(11.12f, 15f, 10f, 13.88f, 10f, 12.5f); curveTo(10f, 11.12f, 11.12f, 10f, 12.5f, 10f)
    curveTo(13.07f, 10f, 13.58f, 10.19f, 14f, 10.51f); verticalLineTo(5f); horizontalLineTo(18f); close()
  } }

  val Settings by lazy { icon("Settings") {
    // Material Rounded Settings cog silhouette (distinct from theme Sun icon)
    moveTo(19.14f, 12.94f)
    curveTo(19.18f, 12.64f, 19.2f, 12.33f, 19.2f, 12f)
    curveTo(19.2f, 11.68f, 19.18f, 11.36f, 19.13f, 11.06f)
    lineTo(21.16f, 9.48f)
    curveTo(21.34f, 9.34f, 21.39f, 9.07f, 21.28f, 8.87f)
    lineTo(19.36f, 5.55f)
    curveTo(19.24f, 5.33f, 18.99f, 5.26f, 18.77f, 5.33f)
    lineTo(16.38f, 6.29f)
    curveTo(15.88f, 5.91f, 15.35f, 5.59f, 14.76f, 5.35f)
    lineTo(14.4f, 2.81f)
    curveTo(14.36f, 2.57f, 14.16f, 2.4f, 13.92f, 2.4f)
    horizontalLineTo(10.08f)
    curveTo(9.84f, 2.4f, 9.65f, 2.57f, 9.61f, 2.81f)
    lineTo(9.25f, 5.35f)
    curveTo(8.66f, 5.59f, 8.12f, 5.92f, 7.63f, 6.29f)
    lineTo(5.24f, 5.33f)
    curveTo(5.02f, 5.25f, 4.77f, 5.33f, 4.65f, 5.55f)
    lineTo(2.74f, 8.87f)
    curveTo(2.62f, 9.08f, 2.66f, 9.34f, 2.86f, 9.48f)
    lineTo(4.89f, 11.06f)
    curveTo(4.84f, 11.36f, 4.8f, 11.69f, 4.8f, 12f)
    curveTo(4.8f, 12.31f, 4.82f, 12.64f, 4.87f, 12.94f)
    lineTo(2.84f, 14.52f)
    curveTo(2.66f, 14.66f, 2.61f, 14.93f, 2.72f, 15.13f)
    lineTo(4.64f, 18.45f)
    curveTo(4.76f, 18.67f, 5.01f, 18.74f, 5.23f, 18.67f)
    lineTo(7.62f, 17.71f)
    curveTo(8.12f, 18.09f, 8.65f, 18.41f, 9.24f, 18.65f)
    lineTo(9.6f, 21.19f)
    curveTo(9.65f, 21.43f, 9.84f, 21.6f, 10.08f, 21.6f)
    horizontalLineTo(13.92f)
    curveTo(14.16f, 21.6f, 14.36f, 21.43f, 14.39f, 21.19f)
    lineTo(14.75f, 18.65f)
    curveTo(15.34f, 18.41f, 15.88f, 18.09f, 16.37f, 17.71f)
    lineTo(18.76f, 18.67f)
    curveTo(18.98f, 18.75f, 19.23f, 18.67f, 19.35f, 18.45f)
    lineTo(21.27f, 15.13f)
    curveTo(21.39f, 14.91f, 21.34f, 14.66f, 21.15f, 14.52f)
    close()
    moveTo(12f, 15.6f)
    curveTo(10.02f, 15.6f, 8.4f, 13.98f, 8.4f, 12f)
    curveTo(8.4f, 10.02f, 10.02f, 8.4f, 12f, 8.4f)
    curveTo(13.98f, 8.4f, 15.6f, 10.02f, 15.6f, 12f)
    curveTo(15.6f, 13.98f, 13.98f, 15.6f, 12f, 15.6f)
    close()
  } }

  val Shield by lazy { icon("Shield") {
    moveTo(12f, 2f); lineTo(4f, 5.5f); verticalLineTo(11.5f)
    curveTo(4f, 16.5f, 7.4f, 21.1f, 12f, 22.5f); curveTo(16.6f, 21.1f, 20f, 16.5f, 20f, 11.5f)
    verticalLineTo(5.5f); close()
  } }

  val Warning by lazy { icon("Warning") {
    moveTo(12f, 3f); lineTo(2f, 20f); horizontalLineTo(22f); close()
    moveTo(13f, 17f); horizontalLineTo(11f); verticalLineTo(15f); horizontalLineTo(13f); close()
    moveTo(13f, 13f); horizontalLineTo(11f); verticalLineTo(9f); horizontalLineTo(13f); close()
  } }

  val Add by lazy { strokeIcon("Add") {
    moveTo(12f, 5f); verticalLineTo(19f); moveTo(5f, 12f); horizontalLineTo(19f)
  } }

  val Delete by lazy { strokeIcon("Delete") {
    moveTo(5f, 6f); horizontalLineTo(19f); moveTo(9f, 6f); verticalLineTo(4f); horizontalLineTo(15f); verticalLineTo(6f)
    moveTo(7f, 6f); lineTo(8f, 20f); horizontalLineTo(16f); lineTo(17f, 6f)
  } }

  val Refresh by lazy { strokeIcon("Refresh") {
    moveTo(19f, 12f); curveTo(19f, 15.87f, 15.87f, 19f, 12f, 19f); curveTo(8.13f, 19f, 5f, 15.87f, 5f, 12f)
    curveTo(5f, 8.13f, 8.13f, 5f, 12f, 5f); curveTo(14.5f, 5f, 16.7f, 6.3f, 17.9f, 8.2f)
    moveTo(18f, 4f); verticalLineTo(8.5f); horizontalLineTo(13.5f)
  } }

  val AutoAwesome by lazy { icon("AutoAwesome") {
    moveTo(12f, 2f); lineTo(14.2f, 8.8f); lineTo(21f, 11f); lineTo(14.2f, 13.2f)
    lineTo(12f, 20f); lineTo(9.8f, 13.2f); lineTo(3f, 11f); lineTo(9.8f, 8.8f); close()
  } }

  val CheckCircle by lazy { strokeIcon("CheckCircle") {
    moveTo(12f, 3f); curveTo(16.97f, 3f, 21f, 7.03f, 21f, 12f); curveTo(21f, 16.97f, 16.97f, 21f, 12f, 21f)
    curveTo(7.03f, 21f, 3f, 16.97f, 3f, 12f); curveTo(3f, 7.03f, 7.03f, 3f, 12f, 3f); close()
    moveTo(8f, 12.2f); lineTo(10.8f, 15f); lineTo(16.2f, 9.5f)
  } }

  val Save by lazy { strokeIcon("Save") {
    moveTo(5f, 4f); horizontalLineTo(16f); lineTo(20f, 8f); verticalLineTo(19f); horizontalLineTo(5f); close()
    moveTo(8f, 4f); verticalLineTo(9f); horizontalLineTo(15f); verticalLineTo(4f)
    moveTo(8f, 19f); verticalLineTo(13f); horizontalLineTo(16f); verticalLineTo(19f)
  } }

  val Upload by lazy { strokeIcon("Upload") {
    moveTo(12f, 16f); verticalLineTo(5f); moveTo(7.5f, 9.5f); lineTo(12f, 5f); lineTo(16.5f, 9.5f)
    moveTo(5f, 19f); horizontalLineTo(19f)
  } }

  val Download by lazy { strokeIcon("Download") {
    moveTo(12f, 4f); verticalLineTo(15f); moveTo(7.5f, 10.5f); lineTo(12f, 15f); lineTo(16.5f, 10.5f)
    moveTo(5f, 19f); horizontalLineTo(19f)
  } }

  val AudioFile by lazy {
    ImageVector.Builder("AudioFile", 24.dp, 24.dp, 24f, 24f).apply {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.9f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        // Document outline with folded top-right corner
        moveTo(6f, 3f); horizontalLineTo(14f); lineTo(19f, 8f); verticalLineTo(20f)
        curveTo(19f, 20.55f, 18.55f, 21f, 18f, 21f); horizontalLineTo(6f)
        curveTo(5.45f, 21f, 5f, 20.55f, 5f, 20f); verticalLineTo(4f)
        curveTo(5f, 3.45f, 5.45f, 3f, 6f, 3f); close()
        moveTo(14f, 3f); verticalLineTo(8f); horizontalLineTo(19f)
        // Music note stem & flag
        moveTo(12.5f, 16.5f); verticalLineTo(11f); lineTo(15.5f, 11.8f)
      }
      // Music note head
      path(fill = SolidColor(Color.Black)) {
        moveTo(10.7f, 14.8f)
        curveTo(11.69f, 14.8f, 12.5f, 15.56f, 12.5f, 16.5f)
        curveTo(12.5f, 17.44f, 11.69f, 18.2f, 10.7f, 18.2f)
        curveTo(9.71f, 18.2f, 8.9f, 17.44f, 8.9f, 16.5f)
        curveTo(8.9f, 15.56f, 9.71f, 14.8f, 10.7f, 14.8f)
        close()
      }
    }.build()
  }

  val Stop by lazy { icon("Stop") {
    moveTo(6f, 6f); horizontalLineTo(18f); verticalLineTo(18f); horizontalLineTo(6f); close()
  } }

  val VolumeUp by lazy { strokeIcon("VolumeUp") {
    moveTo(4f, 9.5f); horizontalLineTo(8f); lineTo(13f, 5.5f); verticalLineTo(18.5f); lineTo(8f, 14.5f); horizontalLineTo(4f); close()
    moveTo(16.5f, 9f); curveTo(18f, 10.5f, 18f, 13.5f, 16.5f, 15f)
    moveTo(19f, 6.8f); curveTo(21.4f, 9.4f, 21.4f, 14.6f, 19f, 17.2f)
  } }

  val Bluetooth by lazy { strokeIcon("Bluetooth") {
    moveTo(7f, 7f); lineTo(17f, 17f); lineTo(12f, 21f); verticalLineTo(3f); lineTo(17f, 7f); lineTo(7f, 17f)
  } }

  val History by lazy { strokeIcon("History") {
    moveTo(12f, 5f); curveTo(15.87f, 5f, 19f, 8.13f, 19f, 12f); curveTo(19f, 15.87f, 15.87f, 19f, 12f, 19f)
    curveTo(8.5f, 19f, 5.6f, 16.4f, 5.1f, 13f)
    moveTo(5f, 7f); verticalLineTo(11f); horizontalLineTo(9f)
    moveTo(12f, 8.5f); verticalLineTo(12f); lineTo(14.8f, 13.8f)
  } }

  val Lan by lazy { strokeIcon("Lan") {
    moveTo(9f, 4f); horizontalLineTo(15f); verticalLineTo(9f); horizontalLineTo(9f); close()
    moveTo(4f, 15f); horizontalLineTo(10f); verticalLineTo(20f); horizontalLineTo(4f); close()
    moveTo(14f, 15f); horizontalLineTo(20f); verticalLineTo(20f); horizontalLineTo(14f); close()
    moveTo(12f, 9f); verticalLineTo(12f); moveTo(7f, 15f); verticalLineTo(12f); horizontalLineTo(17f); verticalLineTo(15f)
  } }

  val LinkOff by lazy { strokeIcon("LinkOff") {
    moveTo(9f, 7f); horizontalLineTo(7f); curveTo(4.24f, 7f, 2f, 9.24f, 2f, 12f)
    curveTo(2f, 14.76f, 4.24f, 17f, 7f, 17f); horizontalLineTo(10f)
    moveTo(15f, 7f); horizontalLineTo(17f); curveTo(19.76f, 7f, 22f, 9.24f, 22f, 12f)
    curveTo(22f, 13.5f, 21.34f, 14.84f, 20.3f, 15.75f)
    moveTo(3.5f, 3.5f); lineTo(20.5f, 20.5f)
  } }

  val Restore by lazy { strokeIcon("Restore") {
    moveTo(5f, 12f); curveTo(5f, 8.13f, 8.13f, 5f, 12f, 5f); curveTo(15.87f, 5f, 19f, 8.13f, 19f, 12f)
    curveTo(19f, 15.87f, 15.87f, 19f, 12f, 19f); curveTo(9.5f, 19f, 7.3f, 17.7f, 6.1f, 15.8f)
    moveTo(5f, 7.5f); verticalLineTo(12f); horizontalLineTo(9.5f)
  } }

  val Star by lazy { icon("Star") {
    moveTo(12f, 2.5f); lineTo(14.9f, 8.5f); lineTo(21.5f, 9.4f); lineTo(16.7f, 14f)
    lineTo(17.9f, 20.5f); lineTo(12f, 17.3f); lineTo(6.1f, 20.5f); lineTo(7.3f, 14f)
    lineTo(2.5f, 9.4f); lineTo(9.1f, 8.5f); close()
  } }

  val StarOutline by lazy { strokeIcon("StarOutline") {
    moveTo(12f, 3f); lineTo(14.8f, 8.7f); lineTo(21f, 9.6f); lineTo(16.5f, 14f)
    lineTo(17.6f, 20.2f); lineTo(12f, 17.2f); lineTo(6.4f, 20.2f); lineTo(7.5f, 14f)
    lineTo(3f, 9.6f); lineTo(9.2f, 8.7f); close()
  } }

  val Share by lazy {
    // Crisp Material Rounded 3-node share glyph (circles + connecting arms)
    ImageVector.Builder("Share", 24.dp, 24.dp, 24f, 24f).apply {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        moveTo(15.4f, 6.5f); lineTo(8.6f, 10.5f)
        moveTo(8.6f, 13.5f); lineTo(15.4f, 17.5f)
      }
      path(fill = SolidColor(Color.Black)) {
        // Top-right node (18, 5, r=2.8)
        moveTo(18f, 2.2f); curveTo(19.55f, 2.2f, 20.8f, 3.45f, 20.8f, 5f)
        curveTo(20.8f, 6.55f, 19.55f, 7.8f, 18f, 7.8f); curveTo(16.45f, 7.8f, 15.2f, 6.55f, 15.2f, 5f)
        curveTo(15.2f, 3.45f, 16.45f, 2.2f, 18f, 2.2f); close()
        // Middle-left node (6, 12, r=2.8)
        moveTo(6f, 9.2f); curveTo(7.55f, 9.2f, 8.8f, 10.45f, 8.8f, 12f)
        curveTo(8.8f, 13.55f, 7.55f, 14.8f, 6f, 14.8f); curveTo(4.45f, 14.8f, 3.2f, 13.55f, 3.2f, 12f)
        curveTo(3.2f, 10.45f, 4.45f, 9.2f, 6f, 9.2f); close()
        // Bottom-right node (18, 19, r=2.8)
        moveTo(18f, 16.2f); curveTo(19.55f, 16.2f, 20.8f, 17.45f, 20.8f, 19f)
        curveTo(20.8f, 20.55f, 19.55f, 21.8f, 18f, 21.8f); curveTo(16.45f, 21.8f, 15.2f, 20.55f, 15.2f, 19f)
        curveTo(15.2f, 17.45f, 16.45f, 16.2f, 18f, 16.2f); close()
      }
    }.build()
  }

  val Copy by lazy { strokeIcon("Copy") {
    moveTo(9f, 9f); horizontalLineTo(19f); verticalLineTo(19f); horizontalLineTo(9f); close()
    moveTo(5f, 15f); verticalLineTo(5f); horizontalLineTo(15f)
  } }

  val FileOpen by lazy { strokeIcon("FileOpen") {
    moveTo(4f, 6f); horizontalLineTo(10f); lineTo(12f, 8f); horizontalLineTo(20f); verticalLineTo(19f); horizontalLineTo(4f); close()
  } }

  val PlayCircle by lazy { strokeIcon("PlayCircle") {
    moveTo(12f, 3f); curveTo(16.97f, 3f, 21f, 7.03f, 21f, 12f); curveTo(21f, 16.97f, 16.97f, 21f, 12f, 21f)
    curveTo(7.03f, 21f, 3f, 16.97f, 3f, 12f); curveTo(3f, 7.03f, 7.03f, 3f, 12f, 3f); close()
    moveTo(10f, 8.5f); lineTo(16f, 12f); lineTo(10f, 15.5f); close()
  } }

  val SystemUpdate by lazy { Download }

  private fun icon(name: String, block: PathBuilder.() -> Unit): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
      path(fill = SolidColor(Color.Black), pathBuilder = block)
    }.build()

  private fun strokeIcon(name: String, block: PathBuilder.() -> Unit): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
        pathBuilder = block,
      )
    }.build()
}
