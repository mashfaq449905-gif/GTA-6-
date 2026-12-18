package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.game.CameraMode
import com.example.game.HudSnapshot
import com.example.game.TimeOfDay
import com.example.gl.GrandCityGlView
import com.example.ui.components.DrivingPedalCluster
import com.example.ui.components.DrivingSteeringPad
import com.example.ui.components.MiniRadar
import com.example.ui.components.SprintButton
import com.example.ui.components.VehicleToggleButton
import com.example.ui.components.VirtualJoystick
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassDark
import com.example.ui.theme.GlassDarkStrong
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OnDarkMuted
import com.example.ui.theme.OnDarkPrimary
import com.example.ui.theme.SkyCyan
import java.util.Locale

@Composable
fun GrandCityScreen(
  viewModel: GrandCityViewModel,
  modifier: Modifier = Modifier,
) {
  val hud by viewModel.hudState.collectAsStateWithLifecycle()
  val lifecycleOwner = LocalLifecycleOwner.current
  val haptics = LocalHapticFeedback.current
  val focusRequester = remember { FocusRequester() }

  // Multi-touch steering / pedal combination states
  var steerLeft by remember { mutableStateOf(false) }
  var steerRight by remember { mutableStateOf(false) }
  var gasHeld by remember { mutableStateOf(false) }
  var revHeld by remember { mutableStateOf(false) }

  // Hardware keyboard states (WASD / Arrows / E)
  val pressedKeys = remember { mutableSetOf<Key>() }

  LaunchedEffect(steerLeft, steerRight) {
    val h = (if (steerRight) 1f else 0f) - (if (steerLeft) 1f else 0f)
    viewModel.setSteering(h)
  }

  LaunchedEffect(gasHeld, revHeld) {
    val v = (if (gasHeld) 1f else 0f) - (if (revHeld) 1f else 0f)
    viewModel.setThrottle(v)
  }

  LaunchedEffect(hud.driving) {
    if (!hud.driving) {
      steerLeft = false
      steerRight = false
      gasHeld = false
      revHeld = false
      viewModel.setBoosting(false)
    } else {
      viewModel.setSprinting(false)
    }
  }

  LaunchedEffect(Unit) { focusRequester.requestFocus() }

  var glViewRef by remember { mutableStateOf<GrandCityGlView?>(null) }
  DisposableEffect(lifecycleOwner, glViewRef) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> glViewRef?.onResume()
        Lifecycle.Event.ON_PAUSE -> glViewRef?.onPause()
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  fun syncKeyboard() {
    val h =
      (if (pressedKeys.contains(Key.D) || pressedKeys.contains(Key.DirectionRight)) 1f else 0f) -
        (if (pressedKeys.contains(Key.A) || pressedKeys.contains(Key.DirectionLeft)) 1f else 0f)
    val v =
      (if (pressedKeys.contains(Key.W) || pressedKeys.contains(Key.DirectionUp)) 1f else 0f) -
        (if (pressedKeys.contains(Key.S) || pressedKeys.contains(Key.DirectionDown)) 1f else 0f)
    viewModel.setKeyboardInput(h, v)
  }

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .focusRequester(focusRequester)
        .focusable()
        .onPreviewKeyEvent { event ->
          when (event.type) {
            KeyEventType.KeyDown -> {
              when (event.key) {
                Key.E -> {
                  viewModel.enterVehicle()
                  true
                }
                Key.C -> {
                  viewModel.cycleCameraMode()
                  true
                }
                Key.T -> {
                  viewModel.cycleTimeOfDay()
                  true
                }
                Key.R -> {
                  viewModel.resetWorld()
                  true
                }
                Key.ShiftLeft,
                Key.ShiftRight -> {
                  viewModel.setBoosting(true)
                  viewModel.setSprinting(true)
                  true
                }
                Key.W,
                Key.A,
                Key.S,
                Key.D,
                Key.DirectionUp,
                Key.DirectionDown,
                Key.DirectionLeft,
                Key.DirectionRight -> {
                  pressedKeys.add(event.key)
                  syncKeyboard()
                  true
                }
                else -> false
              }
            }
            KeyEventType.KeyUp -> {
              when (event.key) {
                Key.ShiftLeft,
                Key.ShiftRight -> {
                  viewModel.setBoosting(false)
                  viewModel.setSprinting(false)
                  true
                }
                Key.W,
                Key.A,
                Key.S,
                Key.D,
                Key.DirectionUp,
                Key.DirectionDown,
                Key.DirectionLeft,
                Key.DirectionRight -> {
                  pressedKeys.remove(event.key)
                  syncKeyboard()
                  true
                }
                else -> false
              }
            }
            else -> false
          }
        }
  ) {
    // Full-screen hardware-accelerated 3D OpenGL ES 2.0 city viewport
    AndroidView(
      factory = { ctx -> GrandCityGlView(ctx, viewModel.engine).also { glViewRef = it } },
      modifier = Modifier.fillMaxSize().testTag("city_3d_viewport"),
    )

    // Floating HUD Overlay respecting notches & gesture navigation bars
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .windowInsetsPadding(WindowInsets.safeDrawing)
          .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
      // Top Left: Mode & Speedometer cluster
      HudTelemetryCard(
        hud = hud,
        modifier = Modifier.align(Alignment.TopStart),
      )

      // Top Right: Action pills + circular MiniRadar
      Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.align(Alignment.TopEnd),
      ) {
        HudTopActionsBar(
          cameraMode = hud.cameraMode,
          timeOfDay = hud.timeOfDay,
          onToggleCamera = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            viewModel.cycleCameraMode()
          },
          onToggleTime = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            viewModel.cycleTimeOfDay()
          },
          onReset = {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            viewModel.resetWorld()
          },
        )
        MiniRadar(hud = hud, size = 86.dp)
      }

      // Bottom subtle hint pill (auto-hides once player starts interacting)
      AnimatedVisibility(
        visible = !hud.hasInteracted,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 148.dp),
      ) {
        Box(
          modifier =
            Modifier
              .clip(RoundedCornerShape(14.dp))
              .background(GlassDarkStrong)
              .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
              .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
          Text(
            text =
              stringResource(
                if (hud.driving) R.string.controls_hint_drive else R.string.controls_hint_walk
              ),
            style = MaterialTheme.typography.labelSmall,
            color = OnDarkPrimary,
            maxLines = 1,
          )
        }
      }

      // Bottom Left Controls: Virtual Joystick (on foot) vs Steering Pad (driving)
      AnimatedContent(
        targetState = hud.driving,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        modifier = Modifier.align(Alignment.BottomStart).padding(bottom = 6.dp),
        label = "left_controls",
      ) { isDriving ->
        if (isDriving) {
          DrivingSteeringPad(
            onSteerLeftChange = { steerLeft = it },
            onSteerRightChange = { steerRight = it },
          )
        } else {
          VirtualJoystick(
            onMove = { x, y -> viewModel.setJoystick(x, y) },
            size = 132.dp,
          )
        }
      }

      // Bottom Right Controls: Enter/Exit Car + Sprint (on foot) or Boost/Gas/Rev (driving)
      Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.align(Alignment.BottomEnd).padding(bottom = 6.dp),
      ) {
        VehicleToggleButton(
          driving = hud.driving,
          isNearCar = hud.isNearCar,
          distanceMeters = hud.distanceToCarMeters,
          onClick = { viewModel.enterVehicle() },
        )

        if (hud.driving) {
          DrivingPedalCluster(
            onGasChange = { gasHeld = it },
            onReverseChange = { revHeld = it },
            onBoostChange = { viewModel.setBoosting(it) },
          )
        } else {
          SprintButton(
            onSprintChange = { viewModel.setSprinting(it) },
          )
        }
      }
    }
  }
}

@Composable
private fun HudTelemetryCard(
  hud: HudSnapshot,
  modifier: Modifier = Modifier,
) {
  val accentColor =
    when {
      hud.boosting -> SkyCyan
      hud.driving -> CrimsonBright
      else -> SkyCyan
    }

  Column(
    verticalArrangement = Arrangement.spacedBy(6.dp),
    modifier = modifier,
  ) {
    // Brand + Mode pill
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier =
        Modifier
          .clip(RoundedCornerShape(16.dp))
          .background(GlassDarkStrong)
          .border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
          .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(26.dp).clip(CircleShape).background(accentColor.copy(alpha = 0.22f)),
      ) {
        Icon(
          imageVector = if (hud.driving) Icons.Rounded.DirectionsCar else Icons.AutoMirrored.Rounded.DirectionsWalk,
          contentDescription = null,
          tint = accentColor,
          modifier = Modifier.size(16.dp),
        )
      }
      Column {
        Text(
          text = stringResource(R.string.app_name).uppercase(Locale.US),
          style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp, letterSpacing = 1.2.sp),
          color = OnDarkPrimary,
          maxLines = 1,
        )
        Text(
          text = stringResource(if (hud.driving) R.string.mode_driving else R.string.mode_on_foot),
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
          color = accentColor,
          maxLines = 1,
        )
      }
    }

    // Live Speedometer pill
    Row(
      verticalAlignment = Alignment.Bottom,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      modifier =
        Modifier
          .testTag("speedometer_display")
          .clip(RoundedCornerShape(16.dp))
          .background(GlassDark)
          .border(
            1.dp,
            if (hud.boosting) SkyCyan.copy(alpha = 0.7f) else GlassBorder,
            RoundedCornerShape(16.dp),
          )
          .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
      Text(
        text = String.format(Locale.US, "%03d", hud.speedKmh),
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 24.sp,
        color = if (hud.boosting) SkyCyan else OnDarkPrimary,
        maxLines = 1,
      )
      Text(
        text = stringResource(R.string.speed_unit),
        fontFamily = JetBrainsMonoFontFamily,
        fontSize = 9.sp,
        color = OnDarkMuted,
        modifier = Modifier.padding(bottom = 3.dp),
        maxLines = 1,
      )
    }

    // Speed bar indicator
    Box(
      modifier =
        Modifier
          .width(96.dp)
          .height(4.dp)
          .clip(RoundedCornerShape(2.dp))
          .background(Color.White.copy(alpha = 0.14f))
    ) {
      val fillFraction = (hud.speedKmh / 120f).coerceIn(0f, 1f)
      Box(
        modifier =
          Modifier
            .fillMaxWidth(fillFraction)
            .height(4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(if (hud.boosting) SkyCyan else if (hud.driving) AmberAccent else SkyCyan)
      )
    }
  }
}

@Composable
private fun HudTopActionsBar(
  cameraMode: CameraMode,
  timeOfDay: TimeOfDay,
  onToggleCamera: () -> Unit,
  onToggleTime: () -> Unit,
  onReset: () -> Unit,
) {
  val cameraIcon =
    when (cameraMode) {
      CameraMode.CHASE -> Icons.Rounded.Videocam
      CameraMode.CLASSIC -> Icons.Rounded.DirectionsCar
      CameraMode.TOP_DOWN -> Icons.Rounded.Map
    }
  val timeIcon =
    when (timeOfDay) {
      TimeOfDay.DAY -> Icons.Rounded.WbSunny
      TimeOfDay.SUNSET -> Icons.Rounded.WbTwilight
      TimeOfDay.NIGHT -> Icons.Rounded.DarkMode
    }
  val timeTint =
    when (timeOfDay) {
      TimeOfDay.DAY -> AmberAccent
      TimeOfDay.SUNSET -> Color(0xFFFF8A65)
      TimeOfDay.NIGHT -> SkyCyan
    }

  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier
        .clip(RoundedCornerShape(18.dp))
        .background(GlassDarkStrong)
        .border(1.dp, GlassBorder, RoundedCornerShape(18.dp)),
  ) {
    IconButton(
      onClick = onToggleCamera,
      modifier = Modifier.testTag("camera_toggle_button"),
    ) {
      Icon(
        imageVector = cameraIcon,
        contentDescription = stringResource(R.string.action_camera),
        tint = OnDarkPrimary,
        modifier = Modifier.size(21.dp),
      )
    }
    Spacer(modifier = Modifier.width(1.dp).height(20.dp).background(GlassBorder))
    IconButton(
      onClick = onToggleTime,
      modifier = Modifier.testTag("time_of_day_button"),
    ) {
      Icon(
        imageVector = timeIcon,
        contentDescription = stringResource(R.string.action_time_of_day),
        tint = timeTint,
        modifier = Modifier.size(21.dp),
      )
    }
    Spacer(modifier = Modifier.width(1.dp).height(20.dp).background(GlassBorder))
    IconButton(
      onClick = onReset,
      modifier = Modifier.testTag("reset_button"),
    ) {
      Icon(
        imageVector = Icons.Rounded.Refresh,
        contentDescription = stringResource(R.string.action_reset),
        tint = OnDarkPrimary,
        modifier = Modifier.size(21.dp),
      )
    }
  }
}
