package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.GrandCityWorld
import com.example.game.HudSnapshot
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassDarkStrong
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OnDarkMuted
import com.example.ui.theme.SkyCyan

/**
 * Circular live radar minimap displaying the road, 60 buildings, trees, car, and hero.
 */
@Composable
fun MiniRadar(
  hud: HudSnapshot,
  modifier: Modifier = Modifier,
  size: Dp = 88.dp,
) {
  val centerXWorld = if (hud.driving) hud.carX else hud.heroX
  val centerZWorld = if (hud.driving) hud.carZ else hud.heroZ
  val worldRadius = 48f // meters shown from center to edge

  Box(
    modifier =
      modifier
        .size(size)
        .testTag("mini_radar")
        .semantics { contentDescription = "City radar minimap" }
        .clip(CircleShape)
        .background(GlassDarkStrong)
        .border(1.5.dp, GlassBorder, CircleShape)
  ) {
    Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
      val cx = this.size.width * 0.5f
      val cy = this.size.height * 0.5f
      val scale = (this.size.width * 0.5f) / worldRadius

      fun mapX(wx: Float): Float = cx - (wx - centerXWorld) * scale
      fun mapZ(wz: Float): Float = cy - (wz - centerZWorld) * scale

      // Subtle radar rings
      drawCircle(Color.White.copy(alpha = 0.08f), radius = this.size.width * 0.25f)
      drawCircle(Color.White.copy(alpha = 0.12f), radius = this.size.width * 0.48f)

      // Main road strip
      val roadLeft = mapX(GrandCityWorld.ROAD_HALF_WIDTH)
      val roadRight = mapX(-GrandCityWorld.ROAD_HALF_WIDTH)
      val roadTop = mapZ(GrandCityWorld.ROAD_MAX_Z)
      val roadBottom = mapZ(GrandCityWorld.ROAD_MIN_Z)
      drawRect(
        color = Color(0xFF475569).copy(alpha = 0.72f),
        topLeft = Offset(roadLeft, roadTop),
        size = Size((roadRight - roadLeft).coerceAtLeast(1f), (roadBottom - roadTop).coerceAtLeast(1f)),
      )

      // Buildings
      for (b in GrandCityWorld.buildings) {
        val bx = mapX(b.x + b.width * 0.5f)
        val bz = mapZ(b.z + b.depth * 0.5f)
        val bw = b.width * scale
        val bh = b.depth * scale
        if (bx + bw < 0f || bx > this.size.width || bz + bh < 0f || bz > this.size.height) continue
        drawRect(
          color = Color(0xFF94A3B8).copy(alpha = 0.58f),
          topLeft = Offset(bx, bz),
          size = Size(bw, bh),
        )
      }

      // Trees
      for (t in GrandCityWorld.trees) {
        val tx = mapX(t.x)
        val tz = mapZ(t.z)
        if (tx < 0f || tx > this.size.width || tz < 0f || tz > this.size.height) continue
        drawCircle(
          color = Color(0xFF4ADE80).copy(alpha = 0.55f),
          radius = (1.6f * scale).coerceAtLeast(1.8f),
          center = Offset(tx, tz),
        )
      }

      // Sports Car marker (crimson diamond)
      val carScreenX = mapX(hud.carX).coerceIn(8f, this.size.width - 8f)
      val carScreenZ = mapZ(hud.carZ).coerceIn(8f, this.size.height - 8f)
      rotate(degrees = -hud.carYawDeg, pivot = Offset(carScreenX, carScreenZ)) {
        val path =
          Path().apply {
            moveTo(carScreenX, carScreenZ - 6f)
            lineTo(carScreenX + 4f, carScreenZ + 5f)
            lineTo(carScreenX - 4f, carScreenZ + 5f)
            close()
          }
        drawPath(path, color = if (hud.driving) AmberAccent else CrimsonBright)
      }

      // Hero marker (cyan dot with arrow when on foot)
      if (!hud.driving) {
        val hx = mapX(hud.heroX)
        val hz = mapZ(hud.heroZ)
        rotate(degrees = -hud.heroYawDeg, pivot = Offset(hx, hz)) {
          val path =
            Path().apply {
              moveTo(hx, hz - 5.5f)
              lineTo(hx + 3.8f, hz + 4f)
              lineTo(hx - 3.8f, hz + 4f)
              close()
            }
          drawPath(path, color = SkyCyan)
        }
      }
    }

    Text(
      text = "N",
      fontFamily = JetBrainsMonoFontFamily,
      fontSize = 8.sp,
      color = OnDarkMuted,
      modifier = Modifier.align(Alignment.TopCenter).padding(top = 3.dp),
    )
  }
}
