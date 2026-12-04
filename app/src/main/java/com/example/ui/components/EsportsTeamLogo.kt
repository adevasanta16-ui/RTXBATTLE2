package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import java.io.ByteArrayOutputStream
import kotlin.math.max

data class EsportsLogoPreset(
  val id: String,
  val label: String,
  val icon: ImageVector,
  val accentColor: Color,
)

val ESPORTS_LOGO_PRESETS: List<EsportsLogoPreset> =
  listOf(
    EsportsLogoPreset("crest:phoenix", "Phoenix", Icons.Rounded.LocalFireDepartment, Color(0xFFFF6D00)),
    EsportsLogoPreset("crest:wolf", "Wolf", Icons.Rounded.Pets, Color(0xFF00E5FF)),
    EsportsLogoPreset("crest:bolt", "Volt", Icons.Rounded.Bolt, Color(0xFFFFC107)),
    EsportsLogoPreset("crest:shield", "Aegis", Icons.Rounded.Shield, Color(0xFF00E676)),
    EsportsLogoPreset("crest:crown", "Royals", Icons.Rounded.MilitaryTech, Color(0xFFFFAB00)),
    EsportsLogoPreset("crest:blaze", "Blaze", Icons.Rounded.Whatshot, Color(0xFFFF3D00)),
    EsportsLogoPreset("crest:apex", "Apex", Icons.Rounded.Diamond, Color(0xFFE040FB)),
    EsportsLogoPreset("crest:nova", "Nova", Icons.Rounded.AutoAwesome, Color(0xFF40C4FF)),
  )

@Composable
fun TeamLogoBadge(
  logoValue: String,
  teamName: String,
  size: Dp = 56.dp,
  modifier: Modifier = Modifier,
) {
  val trimmed = logoValue.trim()
  val decodedBitmap =
    remember(trimmed) {
      if (trimmed.startsWith("data:image/") && trimmed.contains("base64,")) {
        runCatching {
            val base64Part = trimmed.substringAfter("base64,")
            val bytes = Base64.decode(base64Part, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
          }
          .getOrNull()
      } else {
        null
      }
    }

  val preset =
    remember(trimmed) {
      ESPORTS_LOGO_PRESETS.firstOrNull { it.id.equals(trimmed, ignoreCase = true) }
    }

  val ringColor = preset?.accentColor ?: MaterialTheme.colorScheme.primary

  Surface(
    shape = CircleShape,
    color = MaterialTheme.colorScheme.surfaceVariant,
    border = BorderStroke(2.dp, ringColor.copy(alpha = 0.85f)),
    modifier = modifier.size(size),
  ) {
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.radialGradient(
              colors =
                listOf(
                  ringColor.copy(alpha = 0.25f),
                  MaterialTheme.colorScheme.surface,
                )
            )
          ),
      contentAlignment = Alignment.Center,
    ) {
      when {
        decodedBitmap != null -> {
          Image(
            bitmap = decodedBitmap,
            contentDescription = "$teamName logo",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().clip(CircleShape),
          )
        }
        trimmed.startsWith("http://") || trimmed.startsWith("https://") -> {
          AsyncImage(
            model = trimmed,
            contentDescription = "$teamName logo",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().clip(CircleShape),
          )
        }
        else -> {
          val resolved = preset ?: ESPORTS_LOGO_PRESETS.first()
          Icon(
            imageVector = resolved.icon,
            contentDescription = "$teamName logo",
            tint = resolved.accentColor,
            modifier = Modifier.fillMaxSize().padding((size.value * 0.22f).dp),
          )
        }
      }
    }
  }
}

fun encodeUriToLogoDataUri(context: Context, uri: Uri): String? {
  return runCatching {
      val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, boundsOpts)
      }
      val maxDim = max(boundsOpts.outWidth, boundsOpts.outHeight).coerceAtLeast(1)
      var sampleSize = 1
      while (maxDim / sampleSize > 256) {
        sampleSize *= 2
      }
      val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
      val decoded =
        context.contentResolver.openInputStream(uri)?.use { stream ->
          BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

      val targetSize = 120
      val scale = targetSize.toFloat() / max(decoded.width, decoded.height).coerceAtLeast(1)
      val finalBitmap =
        if (scale < 1f) {
          Bitmap.createScaledBitmap(
            decoded,
            (decoded.width * scale).toInt().coerceAtLeast(1),
            (decoded.height * scale).toInt().coerceAtLeast(1),
            true,
          )
        } else {
          decoded
        }

      val out = ByteArrayOutputStream()
      finalBitmap.compress(Bitmap.CompressFormat.JPEG, 76, out)
      val base64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
      "data:image/jpeg;base64,$base64"
    }
    .getOrNull()
}
