package com.example.gl

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.game.GrandCityEngine
import com.example.game.RenderFrameState
import com.example.game.TimeOfDay
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.sin

/**
 * Hardware-accelerated OpenGL ES 2.0 renderer for Grand City.
 * Features:
 * - Sky dome vertical gradient + sun/moon glow
 * - Directional sun lighting + hemisphere ambient fill + specular car reflections
 * - Procedural building window grids (reflecting sky by day, glowing amber at night!)
 * - Procedural asphalt & lawn micro-detail
 * - Dynamic atmospheric fog synced to time of day
 * - Smooth animated hero & red sports car with steering/spinning wheels, brake lights, boost flames & headlight beams
 */
class GrandCityRenderer(private val engine: GrandCityEngine) : GLSurfaceView.Renderer {

  private var cityProgram = 0
  private var skyProgram = 0

  // City shader handles
  private var uMvp = 0
  private var uModel = 0
  private var uSunDir = 0
  private var uSunColor = 0
  private var uAmbientColor = 0
  private var uFogColor = 0
  private var uFogStart = 0
  private var uFogEnd = 0
  private var uCameraPos = 0
  private var uNightFactor = 0
  private var uEmissiveBoost = 0
  private var uAlpha = 0

  private var aPos = 0
  private var aNormal = 0
  private var aColor = 0
  private var aKind = 0

  // Sky shader handles
  private var skyAPos = 0
  private var skyUTopColor = 0
  private var skyUHorizonColor = 0
  private var skyUGlowColor = 0
  private var skyUNightFactor = 0

  // Meshes
  private lateinit var staticCityMesh: MeshData
  private lateinit var carBodyMesh: MeshData
  private lateinit var carTaillightMesh: MeshData
  private lateinit var boostFlamesMesh: MeshData
  private lateinit var headlightBeamsMesh: MeshData
  private lateinit var wheelMesh: MeshData
  private lateinit var heroBodyMesh: MeshData
  private lateinit var heroArmMesh: MeshData
  private lateinit var heroLegMesh: MeshData
  private lateinit var skyQuadBuffer: FloatBuffer

  // Reusable matrices (zero allocation per frame)
  private val projMatrix = FloatArray(16)
  private val viewMatrix = FloatArray(16)
  private val vpMatrix = FloatArray(16)
  private val modelMatrix = FloatArray(16)
  private val partMatrix = FloatArray(16)
  private val mvpMatrix = FloatArray(16)

  private var lastFrameNanos = 0L

  override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
    GLES20.glEnable(GLES20.GL_DEPTH_TEST)
    GLES20.glEnable(GLES20.GL_CULL_FACE)
    GLES20.glCullFace(GLES20.GL_BACK)
    GLES20.glEnable(GLES20.GL_BLEND)
    GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

    cityProgram = linkProgram(CITY_VERTEX_SHADER, CITY_FRAGMENT_SHADER)
    uMvp = GLES20.glGetUniformLocation(cityProgram, "uMvp")
    uModel = GLES20.glGetUniformLocation(cityProgram, "uModel")
    uSunDir = GLES20.glGetUniformLocation(cityProgram, "uSunDir")
    uSunColor = GLES20.glGetUniformLocation(cityProgram, "uSunColor")
    uAmbientColor = GLES20.glGetUniformLocation(cityProgram, "uAmbientColor")
    uFogColor = GLES20.glGetUniformLocation(cityProgram, "uFogColor")
    uFogStart = GLES20.glGetUniformLocation(cityProgram, "uFogStart")
    uFogEnd = GLES20.glGetUniformLocation(cityProgram, "uFogEnd")
    uCameraPos = GLES20.glGetUniformLocation(cityProgram, "uCameraPos")
    uNightFactor = GLES20.glGetUniformLocation(cityProgram, "uNightFactor")
    uEmissiveBoost = GLES20.glGetUniformLocation(cityProgram, "uEmissiveBoost")
    uAlpha = GLES20.glGetUniformLocation(cityProgram, "uAlpha")

    aPos = GLES20.glGetAttribLocation(cityProgram, "aPos")
    aNormal = GLES20.glGetAttribLocation(cityProgram, "aNormal")
    aColor = GLES20.glGetAttribLocation(cityProgram, "aColor")
    aKind = GLES20.glGetAttribLocation(cityProgram, "aKind")

    skyProgram = linkProgram(SKY_VERTEX_SHADER, SKY_FRAGMENT_SHADER)
    skyAPos = GLES20.glGetAttribLocation(skyProgram, "aPos")
    skyUTopColor = GLES20.glGetUniformLocation(skyProgram, "uTopColor")
    skyUHorizonColor = GLES20.glGetUniformLocation(skyProgram, "uHorizonColor")
    skyUGlowColor = GLES20.glGetUniformLocation(skyProgram, "uGlowColor")
    skyUNightFactor = GLES20.glGetUniformLocation(skyProgram, "uNightFactor")

    // Fullscreen clip-space quad for sky gradient
    val quadCoords = floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)
    skyQuadBuffer =
      ByteBuffer.allocateDirect(quadCoords.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
    skyQuadBuffer.put(quadCoords).position(0)

    // Generate procedural 3D meshes
    staticCityMesh = GrandCityMeshes.buildStaticCity()
    carBodyMesh = GrandCityMeshes.buildSportsCarBody()
    carTaillightMesh = GrandCityMeshes.buildCarTaillights()
    boostFlamesMesh = GrandCityMeshes.buildBoostFlames()
    headlightBeamsMesh = GrandCityMeshes.buildHeadlightBeams()
    wheelMesh = GrandCityMeshes.buildWheel()
    heroBodyMesh = GrandCityMeshes.buildHeroBody()
    heroArmMesh = GrandCityMeshes.buildHeroLimb(length = 0.62f, radius = 0.11f, r = 0.10f, g = 0.48f, b = 0.80f)
    heroLegMesh = GrandCityMeshes.buildHeroLimb(length = 0.66f, radius = 0.12f, r = 0.16f, g = 0.20f, b = 0.28f)

    lastFrameNanos = System.nanoTime()
  }

  override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
    GLES20.glViewport(0, 0, width, height)
    val aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
    Matrix.perspectiveM(projMatrix, 0, 56f, aspect, 0.35f, 320f)
  }

  override fun onDrawFrame(gl: GL10?) {
    val now = System.nanoTime()
    val dt =
      if (lastFrameNanos == 0L) 0.016f
      else ((now - lastFrameNanos) / 1_000_000_000.0).toFloat().coerceIn(0f, 0.05f)
    lastFrameNanos = now

    val frame = engine.step(dt)
    renderScene(frame)
  }

  private fun renderScene(frame: RenderFrameState) {
    val topR: Float; val topG: Float; val topB: Float
    val horR: Float; val horG: Float; val horB: Float
    val sunR: Float; val sunG: Float; val sunB: Float
    val ambR: Float; val ambG: Float; val ambB: Float
    val glowR: Float; val glowG: Float; val glowB: Float
    val sunX: Float; val sunY: Float; val sunZ: Float
    val nightFactor: Float
    val fogStart: Float; val fogEnd: Float

    when (frame.timeOfDay) {
      TimeOfDay.DAY -> {
        topR = 0.20f; topG = 0.56f; topB = 0.94f
        horR = 0.78f; horG = 0.90f; horB = 0.99f
        sunR = 1.00f; sunG = 0.96f; sunB = 0.88f
        ambR = 0.48f; ambG = 0.54f; ambB = 0.64f
        glowR = 1.00f; glowG = 0.95f; glowB = 0.80f
        sunX = 0.48f; sunY = 0.76f; sunZ = 0.44f
        nightFactor = 0.0f
        fogStart = 55f; fogEnd = 215f
      }
      TimeOfDay.SUNSET -> {
        topR = 0.22f; topG = 0.24f; topB = 0.52f
        horR = 0.98f; horG = 0.56f; horB = 0.34f
        sunR = 1.00f; sunG = 0.68f; sunB = 0.42f
        ambR = 0.42f; ambG = 0.32f; ambB = 0.44f
        glowR = 1.00f; glowG = 0.76f; glowB = 0.40f
        sunX = -0.68f; sunY = 0.32f; sunZ = 0.65f
        nightFactor = 0.52f
        fogStart = 42f; fogEnd = 185f
      }
      TimeOfDay.NIGHT -> {
        topR = 0.03f; topG = 0.05f; topB = 0.14f
        horR = 0.10f; horG = 0.15f; horB = 0.28f
        sunR = 0.52f; sunG = 0.64f; sunB = 0.92f
        ambR = 0.18f; ambG = 0.22f; ambB = 0.34f
        glowR = 0.72f; glowG = 0.80f; glowB = 1.00f
        sunX = 0.35f; sunY = 0.82f; sunZ = 0.45f
        nightFactor = 1.0f
        fogStart = 35f; fogEnd = 165f
      }
    }

    GLES20.glClearColor(horR, horG, horB, 1f)
    GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

    // 1. Draw vertical sky gradient dome (no depth write)
    GLES20.glDisable(GLES20.GL_DEPTH_TEST)
    GLES20.glDisable(GLES20.GL_CULL_FACE)
    GLES20.glUseProgram(skyProgram)
    GLES20.glUniform3f(skyUTopColor, topR, topG, topB)
    GLES20.glUniform3f(skyUHorizonColor, horR, horG, horB)
    GLES20.glUniform3f(skyUGlowColor, glowR, glowG, glowB)
    GLES20.glUniform1f(skyUNightFactor, nightFactor)
    GLES20.glEnableVertexAttribArray(skyAPos)
    GLES20.glVertexAttribPointer(skyAPos, 2, GLES20.GL_FLOAT, false, 0, skyQuadBuffer)
    GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
    GLES20.glDisableVertexAttribArray(skyAPos)
    GLES20.glEnable(GLES20.GL_DEPTH_TEST)
    GLES20.glEnable(GLES20.GL_CULL_FACE)

    // 2. Build camera view-projection matrix
    Matrix.setLookAtM(
      viewMatrix, 0,
      frame.cameraPosX, frame.cameraPosY, frame.cameraPosZ,
      frame.cameraLookX, frame.cameraLookY, frame.cameraLookZ,
      0f, 1f, 0f,
    )
    Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

    // 3. Configure city shader uniforms
    GLES20.glUseProgram(cityProgram)
    GLES20.glUniform3f(uSunDir, sunX, sunY, sunZ)
    GLES20.glUniform3f(uSunColor, sunR, sunG, sunB)
    GLES20.glUniform3f(uAmbientColor, ambR, ambG, ambB)
    GLES20.glUniform3f(uFogColor, horR, horG, horB)
    GLES20.glUniform1f(uFogStart, fogStart)
    GLES20.glUniform1f(uFogEnd, fogEnd)
    GLES20.glUniform3f(uCameraPos, frame.cameraPosX, frame.cameraPosY, frame.cameraPosZ)
    GLES20.glUniform1f(uNightFactor, nightFactor)
    GLES20.glUniform1f(uEmissiveBoost, 1.0f)
    GLES20.glUniform1f(uAlpha, 1.0f)

    // Draw static city world (ground, road, crosswalks, 60 buildings, 30 trees, streetlamps)
    Matrix.setIdentityM(modelMatrix, 0)
    drawMesh(staticCityMesh, modelMatrix)

    // 4. Draw SportsCar
    val carYawDeg = Math.toDegrees(frame.carYawRad.toDouble()).toFloat()
    val pitchBob = (sin(frame.elapsedSeconds * 16.0).toFloat() * 0.008f) * (kotlin.math.abs(frame.carSpeed) / 15f).coerceIn(0f, 1f)
    Matrix.setIdentityM(modelMatrix, 0)
    Matrix.translateM(modelMatrix, 0, frame.carX, pitchBob, frame.carZ)
    Matrix.rotateM(modelMatrix, 0, carYawDeg, 0f, 1f, 0f)
    drawMesh(carBodyMesh, modelMatrix)

    // Taillights (bright flare when braking!)
    GLES20.glUniform1f(uEmissiveBoost, if (frame.carBraking) 2.1f else 0.7f + nightFactor * 0.8f)
    drawMesh(carTaillightMesh, modelMatrix)

    // Boost nitro flames
    if (frame.carBoosting) {
      val pulse = 0.85f + sin(frame.elapsedSeconds * 42.0).toFloat() * 0.25f
      GLES20.glUniform1f(uEmissiveBoost, 1.8f)
      modelMatrix.copyInto(partMatrix)
      Matrix.scaleM(partMatrix, 0, 1f, 1f, pulse)
      drawMesh(boostFlamesMesh, partMatrix)
    }
    GLES20.glUniform1f(uEmissiveBoost, 1.0f)

    // 4 Wheels (front pair steers + all 4 spin with velocity!)
    val spinDeg = Math.toDegrees(frame.carWheelSpinRad.toDouble()).toFloat()
    val steerDeg = Math.toDegrees(frame.carSteerRad.toDouble()).toFloat()
    drawWheel(modelMatrix, -1.0f, 0.39f, 1.32f, spinDeg, -steerDeg)
    drawWheel(modelMatrix, 1.0f, 0.39f, 1.32f, spinDeg, -steerDeg)
    drawWheel(modelMatrix, -1.0f, 0.39f, -1.32f, spinDeg, 0f)
    drawWheel(modelMatrix, 1.0f, 0.39f, -1.32f, spinDeg, 0f)

    // Headlight ground beams during sunset & night
    if (nightFactor > 0.2f) {
      GLES20.glDepthMask(false)
      GLES20.glUniform1f(uAlpha, nightFactor * 0.28f)
      GLES20.glUniform1f(uEmissiveBoost, 1.35f)
      drawMesh(headlightBeamsMesh, modelMatrix)
      GLES20.glUniform1f(uAlpha, 1.0f)
      GLES20.glUniform1f(uEmissiveBoost, 1.0f)
      GLES20.glDepthMask(true)
    }

    // 5. Draw MainHero (hidden when driving inside the sports car)
    if (!frame.driving) {
      val heroYawDeg = Math.toDegrees(frame.heroYawRad.toDouble()).toFloat()
      val walkBob = if (frame.heroMoving) kotlin.math.abs(sin(frame.heroWalkPhase)) * 0.08f else 0f
      val swingDeg = if (frame.heroMoving) sin(frame.heroWalkPhase) * 34f else 0f

      Matrix.setIdentityM(modelMatrix, 0)
      Matrix.translateM(modelMatrix, 0, frame.heroX, walkBob, frame.heroZ)
      Matrix.rotateM(modelMatrix, 0, heroYawDeg, 0f, 1f, 0f)
      drawMesh(heroBodyMesh, modelMatrix)

      // Swinging arms
      drawHeroLimb(heroArmMesh, modelMatrix, -0.43f, 1.34f, 0f, -swingDeg)
      drawHeroLimb(heroArmMesh, modelMatrix, 0.43f, 1.34f, 0f, swingDeg)
      // Swinging legs
      drawHeroLimb(heroLegMesh, modelMatrix, -0.17f, 0.66f, 0f, swingDeg)
      drawHeroLimb(heroLegMesh, modelMatrix, 0.17f, 0.66f, 0f, -swingDeg)
    }
  }

  private fun drawWheel(
    carMatrix: FloatArray,
    lx: Float,
    ly: Float,
    lz: Float,
    spinDeg: Float,
    steerDeg: Float,
  ) {
    Matrix.translateM(partMatrix, 0, carMatrix, 0, lx, ly, lz)
    if (steerDeg != 0f) {
      Matrix.rotateM(partMatrix, 0, steerDeg, 0f, 1f, 0f)
    }
    Matrix.rotateM(partMatrix, 0, spinDeg, 1f, 0f, 0f)
    drawMesh(wheelMesh, partMatrix)
  }

  private fun drawHeroLimb(
    mesh: MeshData,
    heroMatrix: FloatArray,
    lx: Float,
    ly: Float,
    lz: Float,
    swingDeg: Float,
  ) {
    Matrix.translateM(partMatrix, 0, heroMatrix, 0, lx, ly, lz)
    if (swingDeg != 0f) {
      Matrix.rotateM(partMatrix, 0, swingDeg, 1f, 0f, 0f)
    }
    drawMesh(mesh, partMatrix)
  }

  private fun drawMesh(mesh: MeshData, model: FloatArray) {
    Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, model, 0)
    GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
    GLES20.glUniformMatrix4fv(uModel, 1, false, model, 0)

    val buf = mesh.vertexBuffer
    val stride = MeshBuilder.BYTES_PER_VERTEX

    buf.position(0)
    GLES20.glEnableVertexAttribArray(aPos)
    GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, stride, buf)

    buf.position(3)
    GLES20.glEnableVertexAttribArray(aNormal)
    GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, stride, buf)

    buf.position(6)
    GLES20.glEnableVertexAttribArray(aColor)
    GLES20.glVertexAttribPointer(aColor, 3, GLES20.GL_FLOAT, false, stride, buf)

    buf.position(9)
    GLES20.glEnableVertexAttribArray(aKind)
    GLES20.glVertexAttribPointer(aKind, 1, GLES20.GL_FLOAT, false, stride, buf)

    GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)

    GLES20.glDisableVertexAttribArray(aPos)
    GLES20.glDisableVertexAttribArray(aNormal)
    GLES20.glDisableVertexAttribArray(aColor)
    GLES20.glDisableVertexAttribArray(aKind)
  }

  private fun compileShader(type: Int, src: String): Int {
    val shader = GLES20.glCreateShader(type)
    GLES20.glShaderSource(shader, src)
    GLES20.glCompileShader(shader)
    return shader
  }

  private fun linkProgram(vertSrc: String, fragSrc: String): Int {
    val vert = compileShader(GLES20.GL_VERTEX_SHADER, vertSrc)
    val frag = compileShader(GLES20.GL_FRAGMENT_SHADER, fragSrc)
    val prog = GLES20.glCreateProgram()
    GLES20.glAttachShader(prog, vert)
    GLES20.glAttachShader(prog, frag)
    GLES20.glLinkProgram(prog)
    return prog
  }

  companion object {
    private const val SKY_VERTEX_SHADER = """
      attribute vec2 aPos;
      varying vec2 vUv;
      void main() {
        vUv = aPos * 0.5 + 0.5;
        gl_Position = vec4(aPos, 0.999, 1.0);
      }
    """

    private const val SKY_FRAGMENT_SHADER = """
      precision mediump float;
      varying vec2 vUv;
      uniform vec3 uTopColor;
      uniform vec3 uHorizonColor;
      uniform vec3 uGlowColor;
      uniform float uNightFactor;

      float hash(vec2 p) {
        return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
      }

      void main() {
        float h = clamp(vUv.y, 0.0, 1.0);
        vec3 col = mix(uHorizonColor, uTopColor, pow(h, 0.65));

        // Soft glowing sun / moon disc upper sky
        vec2 sunUv = vec2(0.76, 0.78 - uNightFactor * 0.05);
        float d = length((vUv - sunUv) * vec2(1.0, 1.55));
        float disc = smoothstep(0.085, 0.045, d);
        float halo = exp(-d * 6.5) * (0.42 - uNightFactor * 0.18);
        col = mix(col, uGlowColor, clamp(disc * 0.88 + halo, 0.0, 1.0));

        // Subtle starfield at night
        if (uNightFactor > 0.35 && h > 0.48) {
          vec2 cell = floor(vUv * 85.0);
          float s = hash(cell);
          if (s > 0.994) {
            float twinkle = smoothstep(0.48, 0.88, h) * uNightFactor;
            col += vec3(0.85, 0.90, 1.0) * twinkle * 0.75;
          }
        }
        gl_FragColor = vec4(col, 1.0);
      }
    """

    private const val CITY_VERTEX_SHADER = """
      uniform mat4 uMvp;
      uniform mat4 uModel;
      attribute vec3 aPos;
      attribute vec3 aNormal;
      attribute vec3 aColor;
      attribute float aKind;

      varying vec3 vWorldPos;
      varying vec3 vNormal;
      varying vec3 vColor;
      varying float vKind;

      void main() {
        vec4 worldPos = uModel * vec4(aPos, 1.0);
        vWorldPos = worldPos.xyz;
        vNormal = normalize((uModel * vec4(aNormal, 0.0)).xyz);
        vColor = aColor;
        vKind = aKind;
        gl_Position = uMvp * vec4(aPos, 1.0);
      }
    """

    private const val CITY_FRAGMENT_SHADER = """
      precision mediump float;
      uniform vec3 uSunDir;
      uniform vec3 uSunColor;
      uniform vec3 uAmbientColor;
      uniform vec3 uFogColor;
      uniform float uFogStart;
      uniform float uFogEnd;
      uniform vec3 uCameraPos;
      uniform float uNightFactor;
      uniform float uEmissiveBoost;
      uniform float uAlpha;

      varying vec3 vWorldPos;
      varying vec3 vNormal;
      varying vec3 vColor;
      varying float vKind;

      float hash2(vec2 p) {
        return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453);
      }

      void main() {
        // Soft grounded contact shadows
        if (vKind > 6.5) {
          gl_FragColor = vec4(vColor, 0.34 * uAlpha);
          return;
        }

        // Emissive lights (streetlamps, car headlights, brake lights, boost flame)
        if (vKind > 2.5 && vKind < 3.5) {
          vec3 eCol = vColor * (0.95 + uNightFactor * 0.45) * uEmissiveBoost;
          float dist = length(vWorldPos - uCameraPos);
          float fog = clamp((dist - uFogStart) / (uFogEnd - uFogStart), 0.0, 1.0);
          gl_FragColor = vec4(mix(eCol, uFogColor, fog * 0.55), uAlpha);
          return;
        }

        vec3 n = normalize(vNormal);
        vec3 sunDir = normalize(uSunDir);
        vec3 viewDir = normalize(uCameraPos - vWorldPos);
        float ndl = max(dot(n, sunDir), 0.0);
        // Wrap diffuse lightly for crisp stylized daylight look
        float hemi = 0.5 + 0.5 * n.y;
        vec3 baseCol = vColor;
        vec3 emissive = vec3(0.0);
        float specStrength = 0.08;
        float shininess = 18.0;

        // Procedural skyscraper windows
        if (vKind > 0.5 && vKind < 1.5 && abs(n.y) < 0.3) {
          float u = (abs(n.x) > 0.5) ? vWorldPos.z : vWorldPos.x;
          vec2 winUv = vec2(u * 0.62, vWorldPos.y * 0.42);
          vec2 cell = floor(winUv);
          vec2 f = fract(winUv);
          bool isWindow = (f.x > 0.22 && f.x < 0.78 && f.y > 0.26 && f.y < 0.80 && vWorldPos.y > 2.5);
          if (isWindow) {
            float litSeed = hash2(cell + floor(vWorldPos.xz * 0.1));
            vec3 dayGlass = mix(vec3(0.32, 0.54, 0.74), vec3(0.76, 0.88, 0.98), clamp(vWorldPos.y * 0.04, 0.0, 1.0));
            vec3 nightGlass = vec3(0.11, 0.16, 0.26);
            baseCol = mix(dayGlass, nightGlass, uNightFactor);
            specStrength = 0.55;
            shininess = 42.0;
            // Warm glowing apartment/office windows at sunset & night
            if (uNightFactor > 0.25 && litSeed > 0.42) {
              vec3 warm = mix(vec3(1.0, 0.84, 0.48), vec3(1.0, 0.68, 0.32), litSeed);
              emissive = warm * uNightFactor * 0.85;
            }
          }
        }
        // Subtle asphalt road micro-grain
        else if (vKind > 1.5 && vKind < 2.5) {
          float grain = hash2(floor(vWorldPos.xz * 3.5)) * 0.035 - 0.017;
          baseCol += vec3(grain);
          specStrength = 0.14;
        }
        // Glossy sports car paint
        else if (vKind > 3.5 && vKind < 4.5) {
          specStrength = 0.72;
          shininess = 48.0;
        }
        // Tinted windshield glass
        else if (vKind > 4.5 && vKind < 5.5) {
          specStrength = 0.85;
          shininess = 64.0;
        }
        // Mowed park grass subtle checker patches
        else if (vKind > 5.5 && vKind < 6.5) {
          float checker = mod(floor(vWorldPos.x * 0.14) + floor(vWorldPos.z * 0.14), 2.0);
          baseCol *= mix(0.94, 1.06, checker);
        }

        vec3 halfVec = normalize(sunDir + viewDir);
        float spec = pow(max(dot(n, halfVec), 0.0), shininess) * specStrength;

        vec3 lit = baseCol * (uAmbientColor * (0.72 + 0.35 * hemi) + uSunColor * (ndl * 0.88))
                   + uSunColor * spec * (1.0 - uNightFactor * 0.45)
                   + emissive;

        float dist = length(vWorldPos - uCameraPos);
        float fog = clamp((dist - uFogStart) / (uFogEnd - uFogStart), 0.0, 1.0);
        vec3 finalCol = mix(lit, uFogColor, fog);

        gl_FragColor = vec4(finalCol, uAlpha);
      }
    """
  }
}
