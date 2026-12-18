package com.example.game

import androidx.compose.runtime.Immutable

enum class CameraMode {
  CHASE,
  CLASSIC,
  TOP_DOWN;

  fun next(): CameraMode =
    when (this) {
      CHASE -> CLASSIC
      CLASSIC -> TOP_DOWN
      TOP_DOWN -> CHASE
    }
}

enum class TimeOfDay {
  DAY,
  SUNSET,
  NIGHT;

  fun next(): TimeOfDay =
    when (this) {
      DAY -> SUNSET
      SUNSET -> NIGHT
      NIGHT -> DAY
    }
}

@Immutable
data class BuildingDef(
  val x: Float,
  val z: Float,
  val width: Float,
  val height: Float,
  val depth: Float,
  val colorR: Float,
  val colorG: Float,
  val colorB: Float,
  val accentR: Float,
  val accentG: Float,
  val accentB: Float,
  val hasRoofTower: Boolean,
  val styleSeed: Int,
)

@Immutable
data class TreeDef(
  val x: Float,
  val z: Float,
  val trunkHeight: Float,
  val canopyScale: Float,
  val hueShift: Float,
)

@Immutable
data class StreetLampDef(
  val x: Float,
  val z: Float,
  val armDir: Float, // +1 toward +X, -1 toward -X
)

@Immutable
data class HudSnapshot(
  val driving: Boolean = false,
  val speedKmh: Int = 0,
  val speedNormalized: Float = 0f,
  val heroX: Float = 2f,
  val heroZ: Float = 0f,
  val heroYawDeg: Float = 0f,
  val carX: Float = -3f,
  val carZ: Float = 0f,
  val carYawDeg: Float = 0f,
  val distanceToCarMeters: Int = 5,
  val isNearCar: Boolean = true,
  val cameraMode: CameraMode = CameraMode.CHASE,
  val timeOfDay: TimeOfDay = TimeOfDay.DAY,
  val boosting: Boolean = false,
  val sprinting: Boolean = false,
  val braking: Boolean = false,
  val hasInteracted: Boolean = false,
)

data class Vec3(val x: Float = 0f, val y: Float = 0f, val z: Float = 0f)

data class RenderFrameState(
  val heroX: Float,
  val heroZ: Float,
  val heroYawRad: Float,
  val heroWalkPhase: Float,
  val heroMoving: Boolean,
  val carX: Float,
  val carZ: Float,
  val carYawRad: Float,
  val carWheelSpinRad: Float,
  val carSteerRad: Float,
  val carSpeed: Float,
  val carBraking: Boolean,
  val carBoosting: Boolean,
  val driving: Boolean,
  val cameraPosX: Float,
  val cameraPosY: Float,
  val cameraPosZ: Float,
  val cameraLookX: Float,
  val cameraLookY: Float,
  val cameraLookZ: Float,
  val timeOfDay: TimeOfDay,
  val elapsedSeconds: Float,
)
