package com.example.gl

import android.annotation.SuppressLint
import android.content.Context
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import com.example.game.GrandCityEngine

/**
 * GLSurfaceView wrapper supporting touch-drag camera orbit around the hero or sports car.
 */
@SuppressLint("ViewConstructor")
class GrandCityGlView(
  context: Context,
  private val engine: GrandCityEngine,
) : GLSurfaceView(context) {

  private var lastTouchX = 0f
  private var lastTouchY = 0f
  private var activePointerId = MotionEvent.INVALID_POINTER_ID

  init {
    setEGLContextClientVersion(2)
    setEGLConfigChooser(8, 8, 8, 8, 16, 0)
    setRenderer(GrandCityRenderer(engine))
    renderMode = RENDERMODE_CONTINUOUSLY
  }

  @SuppressLint("ClickableViewAccessibility")
  override fun onTouchEvent(event: MotionEvent): Boolean {
    when (event.actionMasked) {
      MotionEvent.ACTION_DOWN -> {
        activePointerId = event.getPointerId(0)
        lastTouchX = event.x
        lastTouchY = event.y
        return true
      }
      MotionEvent.ACTION_MOVE -> {
        val idx = event.findPointerIndex(activePointerId)
        if (idx >= 0) {
          val x = event.getX(idx)
          val y = event.getY(idx)
          engine.addCameraOrbit(x - lastTouchX, y - lastTouchY)
          lastTouchX = x
          lastTouchY = y
        }
        return true
      }
      MotionEvent.ACTION_UP,
      MotionEvent.ACTION_CANCEL -> {
        activePointerId = MotionEvent.INVALID_POINTER_ID
        return true
      }
    }
    return super.onTouchEvent(event)
  }
}
