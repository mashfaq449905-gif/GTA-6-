package com.example.ui

import androidx.lifecycle.ViewModel
import com.example.game.GrandCityEngine
import com.example.game.HudSnapshot
import kotlinx.coroutines.flow.StateFlow

class GrandCityViewModel : ViewModel() {
  val engine = GrandCityEngine()
  val hudState: StateFlow<HudSnapshot> = engine.hudState

  // Unity-compatible mobile control delegates
  fun forward() = engine.forward()
  fun backward() = engine.backward()
  fun left() = engine.left()
  fun right() = engine.right()
  fun stopMovement() = engine.stopMovement()
  fun enterVehicle() = engine.enterVehicle()

  fun setJoystick(x: Float, y: Float) = engine.setJoystick(x, y)
  fun setSteering(horizontal: Float) = engine.setSteering(horizontal)
  fun setThrottle(vertical: Float) = engine.setThrottle(vertical)
  fun setKeyboardInput(horizontal: Float, vertical: Float) =
    engine.setKeyboardInput(horizontal, vertical)

  fun setSprinting(active: Boolean) = engine.setSprinting(active)
  fun setBoosting(active: Boolean) = engine.setBoosting(active)
  fun cycleCameraMode() = engine.cycleCameraMode()
  fun cycleTimeOfDay() = engine.cycleTimeOfDay()
  fun resetWorld() = engine.resetWorld()
}
