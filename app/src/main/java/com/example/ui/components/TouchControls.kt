package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.EmeraldGo
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassDark
import com.example.ui.theme.GlassDarkStrong
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnDarkPrimary
import com.example.ui.theme.OnDarkSecondary
import com.example.ui.theme.SkyCyan
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Multi-touch friendly analog virtual joystick for smooth 360° walking on foot.
 */
@Composable
fun VirtualJoystick(
  onMove: (x: Float, y: Float) -> Unit,
  modifier: Modifier = Modifier,
  size: Dp = 128.dp,
) {
  val density = LocalDensity.current
  val maxRadiusPx = with(density) { (size * 0.34f).toPx() }
  var knobX by remember { mutableFloatStateOf(0f) }
  var knobY by remember { mutableFloatStateOf(0f) }
  var active by remember { mutableStateOf(false) }

  val ringColor by
    animateColorAsState(
      targetValue = if (active) SkyCyan.copy(alpha = 0.72f) else GlassBorder,
      label = "joystick_ring",
    )

  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .size(size)
        .testTag("walk_joystick")
        .semantics { contentDescription = "Movement joystick" }
        .clip(CircleShape)
        .background(GlassDark)
        .border(2.dp, ringColor, CircleShape)
        .pointerInput(maxRadiusPx) {
          awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            active = true
            val center = Offset(this.size.width * 0.5f, this.size.height * 0.5f)
            fun dispatch(pos: Offset) {
              var dx = pos.x - center.x
              var dy = pos.y - center.y
              val dist = hypot(dx, dy)
              if (dist > maxRadiusPx && dist > 0f) {
                dx = dx / dist * maxRadiusPx
                dy = dy / dist * maxRadiusPx
              }
              knobX = dx
              knobY = dy
              // Screen up (-dy) maps to forward (+y)
              onMove(dx / maxRadiusPx, -dy / maxRadiusPx)
            }
            dispatch(down.position)
            do {
              val event = awaitPointerEvent()
              val change = event.changes.firstOrNull { it.id == down.id }
              if (change != null) {
                dispatch(change.position)
                change.consume()
              }
            } while (event.changes.any { it.id == down.id && it.pressed })
            knobX = 0f
            knobY = 0f
            active = false
            onMove(0f, 0f)
          }
        },
  ) {
    // Subtle directional crosshairs
    Canvas(modifier = Modifier.fillMaxSize().padding(14.dp)) {
      val c = Offset(this.size.width * 0.5f, this.size.height * 0.5f)
      val tick = 10.dp.toPx()
      drawLine(Color.White.copy(alpha = 0.22f), Offset(c.x, 0f), Offset(c.x, tick), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
      drawLine(Color.White.copy(alpha = 0.22f), Offset(c.x, this.size.height), Offset(c.x, this.size.height - tick), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
      drawLine(Color.White.copy(alpha = 0.22f), Offset(0f, c.y), Offset(tick, c.y), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
      drawLine(Color.White.copy(alpha = 0.22f), Offset(this.size.width, c.y), Offset(this.size.width - tick, c.y), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
      drawCircle(Color.White.copy(alpha = 0.08f), radius = maxRadiusPx, style = Stroke(1.5.dp.toPx()))
    }

    // Thumb knob
    Box(
      modifier =
        Modifier
          .offset { IntOffset(knobX.roundToInt(), knobY.roundToInt()) }
          .size(52.dp)
          .clip(CircleShape)
          .background(
            Brush.radialGradient(
              colors =
                if (active) listOf(SkyCyan, Color(0xFF0284C7))
                else listOf(Color(0xFF475569), Color(0xFF1E293B))
            )
          )
          .border(2.dp, Color.White.copy(alpha = if (active) 0.9f else 0.4f), CircleShape)
    )
  }
}

/**
 * Press-and-hold tactile button supporting simultaneous multi-touch (e.g., STEER + GAS).
 */
@Composable
fun HoldControlButton(
  testTag: String,
  contentDescriptionText: String,
  icon: ImageVector,
  label: String? = null,
  activeColor: Color = AmberAccent,
  width: Dp = 68.dp,
  height: Dp = 68.dp,
  onPressChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  var pressed by remember { mutableStateOf(false) }
  val scale by
    animateFloatAsState(
      targetValue = if (pressed) 0.93f else 1f,
      animationSpec = spring(stiffness = Spring.StiffnessHigh),
      label = "hold_scale",
    )
  val bgColor by
    animateColorAsState(
      targetValue = if (pressed) activeColor.copy(alpha = 0.90f) else GlassDarkStrong,
      label = "hold_bg",
    )
  val borderColor by
    animateColorAsState(
      targetValue = if (pressed) Color.White.copy(alpha = 0.85f) else GlassBorder,
      label = "hold_border",
    )
  val contentTint = if (pressed) ObsidianBg else OnDarkPrimary

  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .width(width)
        .height(height)
        .scale(scale)
        .testTag(testTag)
        .semantics { contentDescription = contentDescriptionText }
        .clip(RoundedCornerShape(20.dp))
        .background(bgColor)
        .border(1.5.dp, borderColor, RoundedCornerShape(20.dp))
        .pointerInput(Unit) {
          awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            pressed = true
            onPressChange(true)
            waitForUpOrCancellation()
            pressed = false
            onPressChange(false)
          }
        },
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = contentTint,
        modifier = Modifier.size(if (label == null) 32.dp else 26.dp),
      )
      if (label != null) {
        Text(
          text = label,
          style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
          color = contentTint,
          maxLines = 1,
        )
      }
    }
  }
}

/**
 * Primary Enter / Exit Vehicle button matching GrandCity6.EnterVehicle().
 */
@Composable
fun VehicleToggleButton(
  driving: Boolean,
  isNearCar: Boolean,
  distanceMeters: Int,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val haptics = LocalHapticFeedback.current
  var pressed by remember { mutableStateOf(false) }
  val scale by
    animateFloatAsState(
      targetValue = if (pressed) 0.94f else 1f,
      animationSpec = spring(stiffness = Spring.StiffnessHigh),
      label = "vehicle_btn_scale",
    )
  val elevationBorder by
    animateDpAsState(
      targetValue = if (!driving && isNearCar) 2.5.dp else 1.5.dp,
      label = "vehicle_btn_border",
    )

  val bgBrush =
    when {
      driving -> Brush.linearGradient(listOf(Color(0xFF0EA5E9), Color(0xFF0284C7)))
      isNearCar -> Brush.linearGradient(listOf(CrimsonBright, CrimsonPrimary))
      else -> Brush.linearGradient(listOf(Color(0xCC1F2F4A), Color(0xCC162238)))
    }
  val borderColor =
    when {
      driving -> SkyCyan
      isNearCar -> AmberAccent
      else -> GlassBorder
    }

  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .height(54.dp)
        .scale(scale)
        .testTag("enter_exit_vehicle_button")
        .semantics {
          contentDescription =
            if (driving) "Exit vehicle" else "Enter sports car"
        }
        .clip(RoundedCornerShape(18.dp))
        .background(bgBrush)
        .border(elevationBorder, borderColor, RoundedCornerShape(18.dp))
        .pointerInput(onClick) {
          awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            pressed = true
            val up = waitForUpOrCancellation()
            pressed = false
            if (up != null) {
              haptics.performHapticFeedback(HapticFeedbackType.LongPress)
              onClick()
            }
          }
        }
        .padding(horizontal = 16.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        imageVector = if (driving) Icons.AutoMirrored.Rounded.DirectionsWalk else Icons.Rounded.DirectionsCar,
        contentDescription = null,
        tint = OnDarkPrimary,
        modifier = Modifier.size(22.dp),
      )
      Column {
        Text(
          text = stringResource(if (driving) R.string.action_exit_car else R.string.action_enter_car),
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
          color = OnDarkPrimary,
          maxLines = 1,
        )
        if (!driving) {
          Text(
            text = stringResource(R.string.car_distance_format, distanceMeters),
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 9.sp,
            color = if (isNearCar) AmberAccent else OnDarkSecondary,
            maxLines = 1,
          )
        }
      }
    }
  }
}

/**
 * Steering Left/Right multi-touch button pair for driving mode.
 */
@Composable
fun DrivingSteeringPad(
  onSteerLeftChange: (Boolean) -> Unit,
  onSteerRightChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalAlignment = Alignment.CenterVertically,
    modifier = modifier,
  ) {
    HoldControlButton(
      testTag = "steer_left_button",
      contentDescriptionText = stringResource(R.string.action_left),
      icon = Icons.AutoMirrored.Rounded.ArrowBack,
      activeColor = AmberAccent,
      width = 68.dp,
      height = 72.dp,
      onPressChange = onSteerLeftChange,
    )
    HoldControlButton(
      testTag = "steer_right_button",
      contentDescriptionText = stringResource(R.string.action_right),
      icon = Icons.AutoMirrored.Rounded.ArrowForward,
      activeColor = AmberAccent,
      width = 68.dp,
      height = 72.dp,
      onPressChange = onSteerRightChange,
    )
  }
}

/**
 * Driving Gas / Reverse / Boost pedal cluster.
 */
@Composable
fun DrivingPedalCluster(
  onGasChange: (Boolean) -> Unit,
  onReverseChange: (Boolean) -> Unit,
  onBoostChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val haptics = LocalHapticFeedback.current
  Column(
    horizontalAlignment = Alignment.End,
    verticalArrangement = Arrangement.spacedBy(10.dp),
    modifier = modifier,
  ) {
    HoldControlButton(
      testTag = "boost_button",
      contentDescriptionText = stringResource(R.string.action_nitro),
      icon = Icons.Rounded.Bolt,
      label = stringResource(R.string.action_nitro),
      activeColor = SkyCyan,
      width = 88.dp,
      height = 48.dp,
      onPressChange = { active ->
        if (active) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onBoostChange(active)
      },
    )
    Row(
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalAlignment = Alignment.Bottom,
    ) {
      HoldControlButton(
        testTag = "reverse_button",
        contentDescriptionText = stringResource(R.string.action_reverse),
        icon = Icons.Rounded.KeyboardArrowDown,
        label = stringResource(R.string.action_reverse),
        activeColor = CrimsonBright,
        width = 64.dp,
        height = 68.dp,
        onPressChange = onReverseChange,
      )
      HoldControlButton(
        testTag = "gas_button",
        contentDescriptionText = stringResource(R.string.action_gas),
        icon = Icons.Rounded.KeyboardArrowUp,
        label = stringResource(R.string.action_gas),
        activeColor = EmeraldGo,
        width = 74.dp,
        height = 88.dp,
        onPressChange = onGasChange,
      )
    }
  }
}

@Composable
fun SprintButton(
  onSprintChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  HoldControlButton(
    testTag = "sprint_button",
    contentDescriptionText = stringResource(R.string.action_sprint),
    icon = Icons.Rounded.Speed,
    label = stringResource(R.string.action_sprint),
    activeColor = SkyCyan,
    width = 88.dp,
    height = 50.dp,
    onPressChange = onSprintChange,
    modifier = modifier,
  )
}
