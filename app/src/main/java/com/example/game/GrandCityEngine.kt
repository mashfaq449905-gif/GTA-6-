package com.example.game

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Core simulation engine mirroring GrandCity6.cs:
 * - walkSpeed = 5f
 * - driveSpeed = 15f
 * - turnSpeed = 100f (deg/sec)
 * - Hero starts at (2, 0, 0), SportsCar starts at (-3, 0, 0)
 * - Thread-safe input setters for mobile touch controls & hardware keyboard
 * - Smooth chase camera, classic Unity offset (0, 6, -9), and top-down map camera
 */
class GrandCityEngine {
  companion object {
    const val WALK_SPEED = 5f
    const val SPRINT_SPEED = 8.4f
    const val DRIVE_SPEED = 15f
    const val BOOST_SPEED = 24f
    const val REVERSE_SPEED = 7.5f
    const val TURN_SPEED_DEG = 100f
    const val HERO_RADIUS = 0.55f
    const val CAR_RADIUS = 1.65f
    const val CAR_BOARD_HINT_DISTANCE = 7.5f
    const val MAX_SPEED_KMH = 120f
  }

  private val lock = Any()

  // Hero state
  private var heroX = GrandCityWorld.HERO_START_X
  private var heroZ = GrandCityWorld.HERO_START_Z
  private var heroYawRad = 0f
  private var heroWalkPhase = 0f
  private var heroMoving = false

  // Car state
  private var carX = GrandCityWorld.CAR_START_X
  private var carZ = GrandCityWorld.CAR_START_Z
  private var carYawRad = 0f
  private var carSpeed = 0f
  private var carWheelSpinRad = 0f
  private var carSteerRad = 0f

  // Mode & world state
  private var driving = false
  private var cameraMode = CameraMode.CHASE
  private var timeOfDay = TimeOfDay.DAY
  private var hasInteracted = false
  private var elapsedSeconds = 0f

  // Camera state (smoothed)
  private var camPosX = 2f
  private var camPosY = 6f
  private var camPosZ = -9f
  private var camLookX = 2f
  private var camLookY = 1f
  private var camLookZ = 0f
  private var orbitYawOffset = 0f
  private var orbitPitchOffset = 0f
  private var cameraInitialized = false

  // Control inputs
  private var joyX = 0f
  private var joyY = 0f
  private var btnHorizontal = 0f
  private var btnVertical = 0f
  private var keyHorizontal = 0f
  private var keyVertical = 0f
  private var sprinting = false
  private var boosting = false

  // HUD throttling
  private var hudAccum = 0f
  private val _hudState = MutableStateFlow(buildHudSnapshot())
  val hudState: StateFlow<HudSnapshot> = _hudState.asStateFlow()

  // Unity-compatible mobile control methods
  fun forward() = synchronized(lock) { btnVertical = 1f; hasInteracted = true }
  fun backward() = synchronized(lock) { btnVertical = -1f; hasInteracted = true }
  fun left() = synchronized(lock) { btnHorizontal = -1f; hasInteracted = true }
  fun right() = synchronized(lock) { btnHorizontal = 1f; hasInteracted = true }
  fun stopMovement() = synchronized(lock) {
    btnHorizontal = 0f
    btnVertical = 0f
    joyX = 0f
    joyY = 0f
  }

  fun setJoystick(x: Float, y: Float) = synchronized(lock) {
    joyX = x.coerceIn(-1f, 1f)
    joyY = y.coerceIn(-1f, 1f)
    if (abs(joyX) > 0.05f || abs(joyY) > 0.05f) hasInteracted = true
  }

  fun setSteering(horizontal: Float) = synchronized(lock) {
    btnHorizontal = horizontal.coerceIn(-1f, 1f)
    if (abs(btnHorizontal) > 0.05f) hasInteracted = true
  }

  fun setThrottle(vertical: Float) = synchronized(lock) {
    btnVertical = vertical.coerceIn(-1f, 1f)
    if (abs(btnVertical) > 0.05f) hasInteracted = true
  }

  fun setKeyboardInput(horizontal: Float, vertical: Float) = synchronized(lock) {
    keyHorizontal = horizontal.coerceIn(-1f, 1f)
    keyVertical = vertical.coerceIn(-1f, 1f)
    if (abs(keyHorizontal) > 0.05f || abs(keyVertical) > 0.05f) hasInteracted = true
  }

  fun setSprinting(active: Boolean) = synchronized(lock) {
    sprinting = active
    if (active) hasInteracted = true
  }

  fun setBoosting(active: Boolean) = synchronized(lock) {
    boosting = active
    if (active) hasInteracted = true
  }

  fun enterVehicle() = synchronized(lock) {
    hasInteracted = true
    driving = !driving
    btnHorizontal = 0f
    btnVertical = 0f
    joyX = 0f
    joyY = 0f
    boosting = false
    if (!driving) {
      // Place hero gracefully beside the driver's door (left side of car)
      val sideX = -cos(carYawRad)
      val sideZ = sin(carYawRad)
      val candidateX = carX + sideX * 2.1f
      val candidateZ = carZ + sideZ * 2.1f
      val resolved = resolveCollisions(candidateX, candidateZ, HERO_RADIUS)
      heroX = resolved.first
      heroZ = resolved.second
      heroYawRad = carYawRad
      heroMoving = false
    } else {
      // Gently align hero position with car when inside
      heroX = carX
      heroZ = carZ
    }
    _hudState.value = buildHudSnapshot()
  }

  fun cycleCameraMode(): CameraMode = synchronized(lock) {
    cameraMode = cameraMode.next()
    orbitYawOffset = 0f
    orbitPitchOffset = 0f
    _hudState.value = buildHudSnapshot()
    cameraMode
  }

  fun cycleTimeOfDay(): TimeOfDay = synchronized(lock) {
    timeOfDay = timeOfDay.next()
    _hudState.value = buildHudSnapshot()
    timeOfDay
  }

  fun addCameraOrbit(deltaX: Float, deltaY: Float) = synchronized(lock) {
    orbitYawOffset = (orbitYawOffset - deltaX * 0.006f) % (2f * PI.toFloat())
    orbitPitchOffset = (orbitPitchOffset + deltaY * 0.004f).coerceIn(-0.45f, 0.75f)
  }

  fun resetWorld() = synchronized(lock) {
    heroX = GrandCityWorld.HERO_START_X
    heroZ = GrandCityWorld.HERO_START_Z
    heroYawRad = 0f
    heroWalkPhase = 0f
    heroMoving = false
    carX = GrandCityWorld.CAR_START_X
    carZ = GrandCityWorld.CAR_START_Z
    carYawRad = 0f
    carSpeed = 0f
    carSteerRad = 0f
    driving = false
    boosting = false
    sprinting = false
    orbitYawOffset = 0f
    orbitPitchOffset = 0f
    cameraInitialized = false
    _hudState.value = buildHudSnapshot()
  }

  /**
   * Advances simulation by dt seconds and returns an immutable snapshot for OpenGL ES rendering.
   */
  fun step(rawDt: Float): RenderFrameState {
    val dt = rawDt.coerceIn(0f, 0.05f)
    synchronized(lock) {
      elapsedSeconds += dt

      val combinedH = (joyX + btnHorizontal + keyHorizontal).coerceIn(-1f, 1f)
      val combinedV = (joyY + btnVertical + keyVertical).coerceIn(-1f, 1f)

      if (driving) {
        updateCar(combinedH, combinedV, dt)
        heroX = carX
        heroZ = carZ
        heroYawRad = carYawRad
        heroMoving = false
      } else {
        updateHero(combinedH, combinedV, dt)
        // Car coasts gently to a stop when unoccupied
        if (abs(carSpeed) > 0.01f) {
          val drag = 8f * dt
          carSpeed =
            if (carSpeed > 0f) (carSpeed - drag).coerceAtLeast(0f)
            else (carSpeed + drag).coerceAtMost(0f)
          moveCarBySpeed(dt)
        }
        carSteerRad *= (1f - (8f * dt).coerceAtMost(1f))
      }

      updateCamera(dt)

      hudAccum += dt
      if (hudAccum >= 0.05f) { // ~20 Hz smooth HUD update
        hudAccum = 0f
        _hudState.value = buildHudSnapshot()
      }

      val braking = driving && combinedV < -0.1f && carSpeed > 0.5f

      return RenderFrameState(
        heroX = heroX,
        heroZ = heroZ,
        heroYawRad = heroYawRad,
        heroWalkPhase = heroWalkPhase,
        heroMoving = heroMoving,
        carX = carX,
        carZ = carZ,
        carYawRad = carYawRad,
        carWheelSpinRad = carWheelSpinRad,
        carSteerRad = carSteerRad,
        carSpeed = carSpeed,
        carBraking = braking || (driving && combinedV < -0.1f),
        carBoosting = driving && boosting && combinedV > 0.1f,
        driving = driving,
        cameraPosX = camPosX,
        cameraPosY = camPosY,
        cameraPosZ = camPosZ,
        cameraLookX = camLookX,
        cameraLookY = camLookY,
        cameraLookZ = camLookZ,
        timeOfDay = timeOfDay,
        elapsedSeconds = elapsedSeconds,
      )
    }
  }

  private fun updateHero(inputX: Float, inputY: Float, dt: Float) {
    var mx = inputX
    var mz = inputY
    val mag = sqrt(mx * mx + mz * mz)
    if (mag > 1f) {
      mx /= mag
      mz /= mag
    }

    if (mag > 0.06f) {
      // Align movement relative to camera yaw when in CHASE/CLASSIC so "up" feels intuitive!
      val camForwardX = camLookX - camPosX
      val camForwardZ = camLookZ - camPosZ
      val camLen = hypot(camForwardX, camForwardZ).coerceAtLeast(0.001f)
      val fx = camForwardX / camLen
      val fz = camForwardZ / camLen
      // Right vector on XZ plane (right-handed Y-up: forward × up = (-fz, 0, fx))
      val rx = -fz
      val rz = fx

      val worldMoveX = fx * mz + rx * mx
      val worldMoveZ = fz * mz + rz * mx

      val speed = if (sprinting) SPRINT_SPEED else WALK_SPEED
      val nextX = heroX + worldMoveX * speed * dt
      val nextZ = heroZ + worldMoveZ * speed * dt
      val resolved = resolveCollisions(nextX, nextZ, HERO_RADIUS)
      heroX = resolved.first
      heroZ = resolved.second

      val targetYaw = atan2(worldMoveX, worldMoveZ)
      heroYawRad = lerpAngle(heroYawRad, targetYaw, (12f * dt).coerceAtMost(1f))
      heroWalkPhase += dt * (if (sprinting) 14f else 9.5f) * mag.coerceAtMost(1f)
      heroMoving = true
    } else {
      heroMoving = false
    }
  }

  private fun updateCar(steerInput: Float, throttleInput: Float, dt: Float) {
    val maxForward = if (boosting) BOOST_SPEED else DRIVE_SPEED
    val targetSpeed =
      when {
        throttleInput > 0.05f -> throttleInput * maxForward
        throttleInput < -0.05f -> throttleInput * REVERSE_SPEED
        else -> 0f
      }

    val accel =
      when {
        boosting && throttleInput > 0.1f -> 22f
        throttleInput > 0.05f && carSpeed >= 0f -> 13.5f
        throttleInput < -0.05f && carSpeed > 0.5f -> 26f // Strong brakes
        throttleInput < -0.05f -> 9.5f
        else -> 6.5f // Coast drag
      }

    carSpeed = moveTowards(carSpeed, targetSpeed, accel * dt)

    // Steering wheel visual
    val targetSteer = steerInput * 0.42f
    carSteerRad += (targetSteer - carSteerRad) * (10f * dt).coerceAtMost(1f)

    // Smooth turning (mirrors GrandCity6 turnSpeed = 100 deg/s when driving)
    val speedFactor = (abs(carSpeed) / 3.5f).coerceIn(0f, 1f)
    if (abs(steerInput) > 0.04f && speedFactor > 0.05f) {
      val reverseSign = if (carSpeed >= -0.05f) 1f else -1f
      val turnRadPerSec = (TURN_SPEED_DEG * (PI / 180.0)).toFloat()
      // Right-handed Y-up: increasing yaw turns left (+X is left of +Z? Wait: sin(yaw), cos(yaw))
      // For forward = (sin(yaw), 0, cos(yaw)), turning RIGHT (+steer) decreases yaw.
      carYawRad -= steerInput * turnRadPerSec * speedFactor * reverseSign * dt
    }

    moveCarBySpeed(dt)
  }

  private fun moveCarBySpeed(dt: Float) {
    val fx = sin(carYawRad)
    val fz = cos(carYawRad)
    val nextX = carX + fx * carSpeed * dt
    val nextZ = carZ + fz * carSpeed * dt
    val resolved = resolveCollisions(nextX, nextZ, CAR_RADIUS)
    if (abs(resolved.first - nextX) > 0.01f || abs(resolved.second - nextZ) > 0.01f) {
      carSpeed *= 0.45f // Soft bump slowdown when grazing a building wall
    }
    carX = resolved.first
    carZ = resolved.second
    carWheelSpinRad += (carSpeed * dt) / 0.38f
  }

  private fun resolveCollisions(x: Float, z: Float, radius: Float): Pair<Float, Float> {
    var rx = x.coerceIn(GrandCityWorld.WORLD_MIN_X + radius, GrandCityWorld.WORLD_MAX_X - radius)
    var rz = z.coerceIn(GrandCityWorld.WORLD_MIN_Z + radius, GrandCityWorld.WORLD_MAX_Z - radius)

    // Resolve against all 60 building AABBs
    for (b in GrandCityWorld.buildings) {
      val minX = b.x - b.width * 0.5f
      val maxX = b.x + b.width * 0.5f
      val minZ = b.z - b.depth * 0.5f
      val maxZ = b.z + b.depth * 0.5f

      val closestX = rx.coerceIn(minX, maxX)
      val closestZ = rz.coerceIn(minZ, maxZ)
      val dx = rx - closestX
      val dz = rz - closestZ
      val distSq = dx * dx + dz * dz
      if (distSq < radius * radius) {
        if (distSq > 0.0001f) {
          val dist = sqrt(distSq)
          val push = radius - dist
          rx += (dx / dist) * push
          rz += (dz / dist) * push
        } else {
          // Inside box edge fallback: push out toward road
          rx = if (rx < b.x) minX - radius else maxX + radius
        }
      }
    }

    // Resolve gently against tree trunks
    val treeTrunkRadius = 0.42f
    val minDist = radius + treeTrunkRadius
    for (t in GrandCityWorld.trees) {
      val dx = rx - t.x
      val dz = rz - t.z
      val distSq = dx * dx + dz * dz
      if (distSq < minDist * minDist && distSq > 0.0001f) {
        val dist = sqrt(distSq)
        val push = minDist - dist
        rx += (dx / dist) * push
        rz += (dz / dist) * push
      }
    }

    return rx to rz
  }

  private fun updateCamera(dt: Float) {
    val targetX = if (driving) carX else heroX
    val targetZ = if (driving) carZ else heroZ
    val targetYaw = if (driving) carYawRad else heroYawRad

    // Gradually relax user drag orbit when actively driving
    if (driving && abs(carSpeed) > 3f) {
      orbitYawOffset *= (1f - (1.8f * dt).coerceAtMost(1f))
      orbitPitchOffset *= (1f - (1.8f * dt).coerceAtMost(1f))
    }

    val desiredPosX: Float
    val desiredPosY: Float
    val desiredPosZ: Float
    val desiredLookX: Float
    val desiredLookY: Float
    val desiredLookZ: Float

    when (cameraMode) {
      CameraMode.CHASE -> {
        val speedPull = if (driving) (abs(carSpeed) / BOOST_SPEED) * 3.0f else 0f
        val dist = (if (driving) 10.5f else 8.6f) + speedPull
        val baseHeight = if (driving) 5.2f else 4.8f
        val effectiveYaw = if (driving) targetYaw + orbitYawOffset else orbitYawOffset
        desiredPosX = targetX - sin(effectiveYaw) * dist
        desiredPosY = (baseHeight + orbitPitchOffset * 6f).coerceIn(2.4f, 14f)
        desiredPosZ = targetZ - cos(effectiveYaw) * dist
        desiredLookX = targetX + sin(targetYaw) * (if (driving) 2.6f else 0.5f)
        desiredLookY = if (driving) 1.0f else 1.25f
        desiredLookZ = targetZ + cos(targetYaw) * (if (driving) 2.6f else 0.5f)
      }
      CameraMode.CLASSIC -> {
        // Exact GrandCity6 offset (0, 6, -9) looking at target + up
        val dist = 9f
        val angle = orbitYawOffset
        desiredPosX = targetX - sin(angle) * dist
        desiredPosY = (6f + orbitPitchOffset * 5f).coerceIn(2.8f, 14f)
        desiredPosZ = targetZ - cos(angle) * dist
        desiredLookX = targetX
        desiredLookY = 1.0f
        desiredLookZ = targetZ
      }
      CameraMode.TOP_DOWN -> {
        desiredPosX = targetX
        desiredPosY = 38f
        desiredPosZ = targetZ - 12f
        desiredLookX = targetX
        desiredLookY = 0f
        desiredLookZ = targetZ + 3f
      }
    }

    if (!cameraInitialized) {
      camPosX = desiredPosX
      camPosY = desiredPosY
      camPosZ = desiredPosZ
      camLookX = desiredLookX
      camLookY = desiredLookY
      camLookZ = desiredLookZ
      cameraInitialized = true
    } else {
      val smooth = (1f - kotlin.math.exp(-7.5f * dt)).coerceIn(0f, 1f)
      camPosX += (desiredPosX - camPosX) * smooth
      camPosY += (desiredPosY - camPosY) * smooth
      camPosZ += (desiredPosZ - camPosZ) * smooth
      camLookX += (desiredLookX - camLookX) * smooth
      camLookY += (desiredLookY - camLookY) * smooth
      camLookZ += (desiredLookZ - camLookZ) * smooth
    }
  }

  private fun buildHudSnapshot(): HudSnapshot {
    val dist = hypot(heroX - carX, heroZ - carZ)
    val speedRatio = abs(carSpeed) / DRIVE_SPEED
    val displayKmh =
      if (driving) {
        (abs(carSpeed) * 4.8f).toInt().coerceIn(0, MAX_SPEED_KMH.toInt())
      } else {
        if (heroMoving) (if (sprinting) 18 else 11) else 0
      }

    return HudSnapshot(
      driving = driving,
      speedKmh = displayKmh,
      speedNormalized = (if (driving) speedRatio else if (heroMoving) 0.25f else 0f).coerceIn(0f, 1.4f),
      heroX = heroX,
      heroZ = heroZ,
      heroYawDeg = Math.toDegrees(heroYawRad.toDouble()).toFloat(),
      carX = carX,
      carZ = carZ,
      carYawDeg = Math.toDegrees(carYawRad.toDouble()).toFloat(),
      distanceToCarMeters = dist.toInt(),
      isNearCar = dist <= CAR_BOARD_HINT_DISTANCE,
      cameraMode = cameraMode,
      timeOfDay = timeOfDay,
      boosting = driving && boosting,
      sprinting = !driving && sprinting,
      braking = driving && btnVertical < -0.1f,
      hasInteracted = hasInteracted,
    )
  }

  private fun moveTowards(current: Float, target: Float, maxDelta: Float): Float {
    val diff = target - current
    return when {
      diff > maxDelta -> current + maxDelta
      diff < -maxDelta -> current - maxDelta
      else -> target
    }
  }

  private fun lerpAngle(from: Float, to: Float, t: Float): Float {
    var diff = (to - from) % (2f * PI.toFloat())
    if (diff > PI.toFloat()) diff -= 2f * PI.toFloat()
    if (diff < -PI.toFloat()) diff += 2f * PI.toFloat()
    return from + diff * t
  }
}
