package com.example.gl

import com.example.game.BuildingDef
import com.example.game.GrandCityWorld
import com.example.game.StreetLampDef
import com.example.game.TreeDef
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Packed vertex mesh builder (pos3 + normal3 + color3 + materialKind1 = 10 floats / vertex).
 * Keeps draw calls minimal for smooth 60 FPS OpenGL ES 2.0 rendering across all devices.
 */
class MeshData(val vertexBuffer: FloatBuffer, val vertexCount: Int)

class MeshBuilder(initialCapacityFloats: Int = 2048) {
  companion object {
    const val FLOATS_PER_VERTEX = 10
    const val BYTES_PER_VERTEX = FLOATS_PER_VERTEX * 4

    const val MAT_MATTE = 0f
    const val MAT_BUILDING = 1f
    const val MAT_ASPHALT = 2f
    const val MAT_EMISSIVE = 3f
    const val MAT_CAR_PAINT = 4f
    const val MAT_GLASS = 5f
    const val MAT_GRASS = 6f
    const val MAT_SHADOW = 7f
  }

  private var data = FloatArray(initialCapacityFloats)
  private var size = 0

  private fun ensureCapacity(extra: Int) {
    if (size + extra > data.size) {
      val newCap = maxOf(data.size * 2, size + extra)
      data = data.copyOf(newCap)
    }
  }

  fun vertex(
    x: Float,
    y: Float,
    z: Float,
    nx: Float,
    ny: Float,
    nz: Float,
    r: Float,
    g: Float,
    b: Float,
    kind: Float,
  ) {
    ensureCapacity(FLOATS_PER_VERTEX)
    data[size++] = x
    data[size++] = y
    data[size++] = z
    data[size++] = nx
    data[size++] = ny
    data[size++] = nz
    data[size++] = r
    data[size++] = g
    data[size++] = b
    data[size++] = kind
  }

  fun addQuad(
    x0: Float, y0: Float, z0: Float,
    x1: Float, y1: Float, z1: Float,
    x2: Float, y2: Float, z2: Float,
    x3: Float, y3: Float, z3: Float,
    nx: Float, ny: Float, nz: Float,
    r: Float, g: Float, b: Float,
    kind: Float = MAT_MATTE,
  ) {
    // Two CCW triangles: 0-1-2, 0-2-3
    vertex(x0, y0, z0, nx, ny, nz, r, g, b, kind)
    vertex(x1, y1, z1, nx, ny, nz, r, g, b, kind)
    vertex(x2, y2, z2, nx, ny, nz, r, g, b, kind)

    vertex(x0, y0, z0, nx, ny, nz, r, g, b, kind)
    vertex(x2, y2, z2, nx, ny, nz, r, g, b, kind)
    vertex(x3, y3, z3, nx, ny, nz, r, g, b, kind)
  }

  fun addBox(
    cx: Float,
    cy: Float,
    cz: Float,
    sx: Float,
    sy: Float,
    sz: Float,
    r: Float,
    g: Float,
    b: Float,
    kind: Float = MAT_MATTE,
    topKind: Float = kind,
    topScale: Float = 1.06f,
    sideShade: Float = 0.94f,
  ) {
    val hx = sx * 0.5f
    val hy = sy * 0.5f
    val hz = sz * 0.5f
    val x0 = cx - hx
    val x1 = cx + hx
    val y0 = cy - hy
    val y1 = cy + hy
    val z0 = cz - hz
    val z1 = cz + hz

    // Top (+Y)
    val tr = (r * topScale).coerceAtMost(1f)
    val tg = (g * topScale).coerceAtMost(1f)
    val tb = (b * topScale).coerceAtMost(1f)
    addQuad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0f, 1f, 0f, tr, tg, tb, topKind)
    // Bottom (-Y)
    addQuad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0f, -1f, 0f, r * 0.6f, g * 0.6f, b * 0.6f, topKind)
    // Front (+Z)
    addQuad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0f, 0f, 1f, r, g, b, kind)
    // Back (-Z)
    addQuad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0f, 0f, -1f, r * sideShade, g * sideShade, b * sideShade, kind)
    // Right (+X)
    addQuad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1f, 0f, 0f, r * sideShade, g * sideShade, b * sideShade, kind)
    // Left (-X)
    addQuad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1f, 0f, 0f, r * sideShade, g * sideShade, b * sideShade, kind)
  }

  fun addCylinder(
    cx: Float,
    cy: Float,
    cz: Float,
    radiusBottom: Float,
    radiusTop: Float,
    height: Float,
    segments: Int,
    r: Float,
    g: Float,
    b: Float,
    kind: Float = MAT_MATTE,
  ) {
    val y0 = cy - height * 0.5f
    val y1 = cy + height * 0.5f
    val step = (2.0 * PI / segments).toFloat()
    for (i in 0 until segments) {
      val a0 = i * step
      val a1 = (i + 1) * step
      val c0 = cos(a0)
      val s0 = sin(a0)
      val c1 = cos(a1)
      val s1 = sin(a1)
      val nx = cos((a0 + a1) * 0.5f)
      val nz = sin((a0 + a1) * 0.5f)

      val x0b = cx + c0 * radiusBottom
      val z0b = cz + s0 * radiusBottom
      val x1b = cx + c1 * radiusBottom
      val z1b = cz + s1 * radiusBottom

      val x0t = cx + c0 * radiusTop
      val z0t = cz + s0 * radiusTop
      val x1t = cx + c1 * radiusTop
      val z1t = cz + s1 * radiusTop

      addQuad(x1b, y0, z1b, x0b, y0, z0b, x0t, y1, z0t, x1t, y1, z1t, nx, 0.15f, nz, r, g, b, kind)

      if (radiusTop > 0.001f) {
        vertex(cx, y1, cz, 0f, 1f, 0f, r, g, b, kind)
        vertex(x1t, y1, z1t, 0f, 1f, 0f, r, g, b, kind)
        vertex(x0t, y1, z0t, 0f, 1f, 0f, r, g, b, kind)
      }
      if (radiusBottom > 0.001f) {
        vertex(cx, y0, cz, 0f, -1f, 0f, r * 0.7f, g * 0.7f, b * 0.7f, kind)
        vertex(x0b, y0, z0b, 0f, -1f, 0f, r * 0.7f, g * 0.7f, b * 0.7f, kind)
        vertex(x1b, y0, z1b, 0f, -1f, 0f, r * 0.7f, g * 0.7f, b * 0.7f, kind)
      }
    }
  }

  /**
   * Builds a horizontal cylinder aligned along the X axis (for car wheels).
   */
  fun addWheelCylinder(
    cx: Float,
    cy: Float,
    cz: Float,
    radius: Float,
    width: Float,
    segments: Int,
    tireR: Float, tireG: Float, tireB: Float,
    rimR: Float, rimG: Float, rimB: Float,
  ) {
    val hx = width * 0.5f
    val x0 = cx - hx
    val x1 = cx + hx
    val step = (2.0 * PI / segments).toFloat()
    for (i in 0 until segments) {
      val a0 = i * step
      val a1 = (i + 1) * step
      val y0 = cy + cos(a0) * radius
      val z0 = cz + sin(a0) * radius
      val y1 = cy + cos(a1) * radius
      val z1 = cz + sin(a1) * radius
      val ny = cos((a0 + a1) * 0.5f)
      val nz = sin((a0 + a1) * 0.5f)

      // Tread
      addQuad(x0, y0, z0, x0, y1, z1, x1, y1, z1, x1, y0, z0, 0f, ny, nz, tireR, tireG, tireB, MAT_MATTE)

      // Outer spoke cap (+X)
      val spokeShade = if (i % 2 == 0) 1f else 0.78f
      vertex(x1, cy, cz, 1f, 0f, 0f, rimR * spokeShade, rimG * spokeShade, rimB * spokeShade, MAT_CAR_PAINT)
      vertex(x1, y0, z0, 1f, 0f, 0f, rimR * spokeShade, rimG * spokeShade, rimB * spokeShade, MAT_CAR_PAINT)
      vertex(x1, y1, z1, 1f, 0f, 0f, rimR * spokeShade, rimG * spokeShade, rimB * spokeShade, MAT_CAR_PAINT)

      // Inner cap (-X)
      vertex(x0, cy, cz, -1f, 0f, 0f, rimR * 0.8f, rimG * 0.8f, rimB * 0.8f, MAT_CAR_PAINT)
      vertex(x0, y1, z1, -1f, 0f, 0f, rimR * 0.8f, rimG * 0.8f, rimB * 0.8f, MAT_CAR_PAINT)
      vertex(x0, y0, z0, -1f, 0f, 0f, rimR * 0.8f, rimG * 0.8f, rimB * 0.8f, MAT_CAR_PAINT)
    }
  }

  fun addDisc(
    cx: Float,
    y: Float,
    cz: Float,
    rx: Float,
    rz: Float,
    segments: Int,
    r: Float,
    g: Float,
    b: Float,
    kind: Float,
  ) {
    val step = (2.0 * PI / segments).toFloat()
    for (i in 0 until segments) {
      val a0 = i * step
      val a1 = (i + 1) * step
      vertex(cx, y, cz, 0f, 1f, 0f, r, g, b, kind)
      vertex(cx + cos(a1) * rx, y, cz + sin(a1) * rz, 0f, 1f, 0f, r, g, b, kind)
      vertex(cx + cos(a0) * rx, y, cz + sin(a0) * rz, 0f, 1f, 0f, r, g, b, kind)
    }
  }

  fun build(): MeshData {
    val buffer =
      ByteBuffer.allocateDirect(size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
    buffer.put(data, 0, size)
    buffer.position(0)
    return MeshData(buffer, size / FLOATS_PER_VERTEX)
  }
}

object GrandCityMeshes {
  fun buildStaticCity(): MeshData {
    val mb = MeshBuilder(65536)

    // Wide grassy city ground plane
    mb.addQuad(
      -180f, 0f, 360f,
      180f, 0f, 360f,
      180f, 0f, -150f,
      -180f, 0f, -150f,
      0f, 1f, 0f,
      0.34f, 0.56f, 0.30f,
      MeshBuilder.MAT_GRASS,
    )

    // Concrete city foundation pads under building rows
    val padZCenter = (GrandCityWorld.ROAD_MIN_Z + GrandCityWorld.ROAD_MAX_Z) * 0.5f
    val padLength = GrandCityWorld.ROAD_MAX_Z - GrandCityWorld.ROAD_MIN_Z + 12f
    mb.addBox(-19f, 0.03f, padZCenter, 19f, 0.06f, padLength, 0.68f, 0.67f, 0.64f)
    mb.addBox(19f, 0.03f, padZCenter, 19f, 0.06f, padLength, 0.68f, 0.67f, 0.64f)

    // Raised sidewalks flanking the main road
    val swHalf = GrandCityWorld.SIDEWALK_WIDTH * 0.5f
    val swOffset = GrandCityWorld.ROAD_HALF_WIDTH + swHalf
    mb.addBox(-swOffset, 0.09f, padZCenter, GrandCityWorld.SIDEWALK_WIDTH, 0.18f, padLength, 0.78f, 0.76f, 0.72f)
    mb.addBox(swOffset, 0.09f, padZCenter, GrandCityWorld.SIDEWALK_WIDTH, 0.18f, padLength, 0.78f, 0.76f, 0.72f)

    // Curb accent strips
    mb.addBox(-(GrandCityWorld.ROAD_HALF_WIDTH + 0.15f), 0.105f, padZCenter, 0.3f, 0.21f, padLength, 0.86f, 0.84f, 0.80f)
    mb.addBox(GrandCityWorld.ROAD_HALF_WIDTH + 0.15f, 0.105f, padZCenter, 0.3f, 0.21f, padLength, 0.86f, 0.84f, 0.80f)

    // Main asphalt avenue road (matches GrandCity6 width = 12)
    mb.addQuad(
      -GrandCityWorld.ROAD_HALF_WIDTH, 0.05f, GrandCityWorld.ROAD_MAX_Z,
      GrandCityWorld.ROAD_HALF_WIDTH, 0.05f, GrandCityWorld.ROAD_MAX_Z,
      GrandCityWorld.ROAD_HALF_WIDTH, 0.05f, GrandCityWorld.ROAD_MIN_Z,
      -GrandCityWorld.ROAD_HALF_WIDTH, 0.05f, GrandCityWorld.ROAD_MIN_Z,
      0f, 1f, 0f,
      0.21f, 0.23f, 0.27f,
      MeshBuilder.MAT_ASPHALT,
    )

    // White shoulder lines
    for (side in floatArrayOf(-1f, 1f)) {
      val lx = side * (GrandCityWorld.ROAD_HALF_WIDTH - 0.55f)
      mb.addQuad(
        lx - 0.1f, 0.065f, GrandCityWorld.ROAD_MAX_Z,
        lx + 0.1f, 0.065f, GrandCityWorld.ROAD_MAX_Z,
        lx + 0.1f, 0.065f, GrandCityWorld.ROAD_MIN_Z,
        lx - 0.1f, 0.065f, GrandCityWorld.ROAD_MIN_Z,
        0f, 1f, 0f,
        0.92f, 0.93f, 0.95f,
      )
    }

    // Amber dashed double center lane markings
    var z = GrandCityWorld.ROAD_MIN_Z + 4f
    while (z < GrandCityWorld.ROAD_MAX_Z - 4f) {
      mb.addQuad(-0.18f, 0.068f, z + 3.2f, -0.04f, 0.068f, z + 3.2f, -0.04f, 0.068f, z, -0.18f, 0.068f, z, 0f, 1f, 0f, 0.98f, 0.72f, 0.12f)
      mb.addQuad(0.04f, 0.068f, z + 3.2f, 0.18f, 0.068f, z + 3.2f, 0.18f, 0.068f, z, 0.04f, 0.068f, z, 0f, 1f, 0f, 0.98f, 0.72f, 0.12f)
      z += 7.0f
    }

    // Crosswalks every 48 meters
    var cz = -12f
    while (cz < 250f) {
      for (stripe in -4..4) {
        val sx = stripe * 1.15f
        mb.addQuad(sx - 0.34f, 0.068f, cz + 1.6f, sx + 0.34f, 0.068f, cz + 1.6f, sx + 0.34f, 0.068f, cz - 1.6f, sx - 0.34f, 0.068f, cz - 1.6f, 0f, 1f, 0f, 0.90f, 0.91f, 0.93f)
      }
      cz += 52f
    }

    // End-of-avenue rotary barriers/plaza markers
    mb.addBox(0f, 0.35f, GrandCityWorld.ROAD_MAX_Z - 1f, 12f, 0.7f, 0.8f, 0.90f, 0.32f, 0.25f)
    mb.addBox(0f, 0.35f, GrandCityWorld.ROAD_MIN_Z + 1f, 12f, 0.7f, 0.8f, 0.90f, 0.32f, 0.25f)

    // 60 City buildings
    for (b in GrandCityWorld.buildings) {
      addBuilding(mb, b)
    }

    // 30 City trees
    for (t in GrandCityWorld.trees) {
      addTree(mb, t)
    }

    // Streetlamps along boulevard
    for (lamp in GrandCityWorld.streetLamps) {
      addStreetLamp(mb, lamp)
    }

    return mb.build()
  }

  private fun addBuilding(mb: MeshBuilder, b: BuildingDef) {
    // Contact ground shadow pad
    mb.addDisc(b.x + 0.6f, 0.07f, b.z + 0.5f, b.width * 0.62f, b.depth * 0.62f, 8, 0.08f, 0.10f, 0.14f, MeshBuilder.MAT_SHADOW)

    // Ground lobby podium band
    mb.addBox(b.x, 1.1f, b.z, b.width + 0.35f, 2.2f, b.depth + 0.35f, b.accentR, b.accentG, b.accentB, MeshBuilder.MAT_MATTE)

    // Main tower with procedural windows
    mb.addBox(
      cx = b.x,
      cy = b.height * 0.5f,
      cz = b.z,
      sx = b.width,
      sy = b.height,
      sz = b.depth,
      r = b.colorR,
      g = b.colorG,
      b = b.colorB,
      kind = MeshBuilder.MAT_BUILDING,
      topKind = MeshBuilder.MAT_MATTE,
      topScale = 0.78f,
    )

    // Roof parapet trim
    mb.addBox(
      cx = b.x,
      cy = b.height + 0.32f,
      cz = b.z,
      sx = b.width + 0.3f,
      sy = 0.64f,
      sz = b.depth + 0.3f,
      r = b.accentR,
      g = b.accentG,
      b = b.accentB,
    )

    // Optional rooftop penthouse/AC box
    if (b.hasRoofTower) {
      val th = 1.6f + (b.styleSeed % 3) * 0.8f
      mb.addBox(
        cx = b.x + (if (b.styleSeed % 2 == 0) 0.6f else -0.6f),
        cy = b.height + 0.6f + th * 0.5f,
        cz = b.z,
        sx = b.width * 0.42f,
        sy = th,
        sz = b.depth * 0.42f,
        r = b.colorR * 0.85f,
        g = b.colorG * 0.85f,
        b = b.colorB * 0.85f,
      )
      // Tiny red aviation beacon on tallest skyscrapers
      if (b.height > 20f) {
        mb.addBox(b.x, b.height + 0.6f + th + 1.1f, b.z, 0.14f, 2.2f, 0.14f, 0.5f, 0.54f, 0.60f)
        mb.addBox(b.x, b.height + 0.6f + th + 2.3f, b.z, 0.32f, 0.32f, 0.32f, 1.0f, 0.25f, 0.22f, MeshBuilder.MAT_EMISSIVE)
      }
    }
  }

  private fun addTree(mb: MeshBuilder, t: TreeDef) {
    // Contact shadow
    mb.addDisc(t.x + 0.25f, 0.19f, t.z + 0.25f, 1.45f * t.canopyScale, 1.45f * t.canopyScale, 10, 0.08f, 0.10f, 0.12f, MeshBuilder.MAT_SHADOW)
    // Trunk
    mb.addCylinder(t.x, t.trunkHeight * 0.5f, t.z, 0.32f, 0.22f, t.trunkHeight, 7, 0.42f, 0.27f, 0.16f)
    // Layered stylized canopies
    val r1 = (0.18f + t.hueShift * 0.5f).coerceIn(0.10f, 0.35f)
    val g1 = (0.56f + t.hueShift).coerceIn(0.38f, 0.72f)
    val b1 = (0.24f - t.hueShift * 0.3f).coerceIn(0.12f, 0.34f)
    val s = t.canopyScale
    mb.addCylinder(t.x, t.trunkHeight + 0.75f * s, t.z, 1.45f * s, 0.55f * s, 1.6f * s, 8, r1, g1, b1)
    mb.addCylinder(t.x, t.trunkHeight + 1.85f * s, t.z, 1.08f * s, 0.12f * s, 1.45f * s, 8, r1 * 1.12f, (g1 * 1.12f).coerceAtMost(0.85f), b1 * 1.1f)
  }

  private fun addStreetLamp(mb: MeshBuilder, lamp: StreetLampDef) {
    val poleH = 5.4f
    mb.addCylinder(lamp.x, poleH * 0.5f, lamp.z, 0.14f, 0.09f, poleH, 6, 0.26f, 0.30f, 0.36f)
    val armX = lamp.x + lamp.armDir * 0.85f
    mb.addBox(armX, poleH - 0.1f, lamp.z, 1.7f, 0.12f, 0.14f, 0.28f, 0.32f, 0.38f)
    val bulbX = lamp.x + lamp.armDir * 1.55f
    mb.addBox(bulbX, poleH - 0.24f, lamp.z, 0.42f, 0.18f, 0.28f, 1.0f, 0.90f, 0.62f, MeshBuilder.MAT_EMISSIVE)
  }

  /**
   * Sleek crimson sports car body (approx 2.0m wide x 4.2m long, local forward = +Z).
   */
  fun buildSportsCarBody(): MeshData {
    val mb = MeshBuilder(4096)
    // Contact shadow slightly below car
    mb.addDisc(0f, 0.08f, 0f, 1.38f, 2.55f, 12, 0.04f, 0.05f, 0.08f, MeshBuilder.MAT_SHADOW)

    // Lower dark chassis skirt
    mb.addBox(0f, 0.36f, 0f, 1.96f, 0.24f, 4.18f, 0.14f, 0.15f, 0.18f)
    // Main crimson sculpted lower body
    mb.addBox(0f, 0.64f, 0.02f, 2.02f, 0.42f, 4.22f, 0.90f, 0.17f, 0.17f, MeshBuilder.MAT_CAR_PAINT)
    // Front low splitter hood lip
    mb.addBox(0f, 0.56f, 2.04f, 1.92f, 0.28f, 0.45f, 0.82f, 0.14f, 0.15f, MeshBuilder.MAT_CAR_PAINT)
    // Racing center stripe (white/silver)
    mb.addBox(0f, 0.86f, 1.15f, 0.26f, 0.04f, 1.85f, 0.96f, 0.96f, 0.98f, MeshBuilder.MAT_CAR_PAINT)
    mb.addBox(0f, 0.86f, -1.55f, 0.26f, 0.04f, 1.0f, 0.96f, 0.96f, 0.98f, MeshBuilder.MAT_CAR_PAINT)

    // Aerodynamic cabin canopy
    mb.addBox(0f, 1.08f, -0.18f, 1.56f, 0.48f, 1.95f, 0.84f, 0.14f, 0.15f, MeshBuilder.MAT_CAR_PAINT)
    // Tinted windshield (+Z) & rear window (-Z) & side windows
    mb.addBox(0f, 1.07f, 0.82f, 1.44f, 0.40f, 0.16f, 0.16f, 0.26f, 0.36f, MeshBuilder.MAT_GLASS)
    mb.addBox(0f, 1.07f, -1.16f, 1.40f, 0.36f, 0.14f, 0.14f, 0.22f, 0.32f, MeshBuilder.MAT_GLASS)
    mb.addBox(0.79f, 1.07f, -0.15f, 0.08f, 0.34f, 1.45f, 0.16f, 0.25f, 0.35f, MeshBuilder.MAT_GLASS)
    mb.addBox(-0.79f, 1.07f, -0.15f, 0.08f, 0.34f, 1.45f, 0.16f, 0.25f, 0.35f, MeshBuilder.MAT_GLASS)

    // Rear GT wing spoiler + pylons
    mb.addBox(-0.56f, 0.96f, -1.86f, 0.10f, 0.30f, 0.24f, 0.16f, 0.17f, 0.20f)
    mb.addBox(0.56f, 0.96f, -1.86f, 0.10f, 0.30f, 0.24f, 0.16f, 0.17f, 0.20f)
    mb.addBox(0f, 1.15f, -1.90f, 1.88f, 0.08f, 0.38f, 0.14f, 0.15f, 0.18f, MeshBuilder.MAT_CAR_PAINT)

    // Headlights (+Z front)
    mb.addBox(-0.68f, 0.66f, 2.24f, 0.44f, 0.16f, 0.08f, 1.0f, 0.97f, 0.84f, MeshBuilder.MAT_EMISSIVE)
    mb.addBox(0.68f, 0.66f, 2.24f, 0.44f, 0.16f, 0.08f, 1.0f, 0.97f, 0.84f, MeshBuilder.MAT_EMISSIVE)

    // Side mirrors
    mb.addBox(-1.05f, 0.92f, 0.56f, 0.22f, 0.12f, 0.16f, 0.90f, 0.17f, 0.17f, MeshBuilder.MAT_CAR_PAINT)
    mb.addBox(1.05f, 0.92f, 0.56f, 0.22f, 0.12f, 0.16f, 0.90f, 0.17f, 0.17f, MeshBuilder.MAT_CAR_PAINT)

    // Exhaust pipes (-Z rear)
    mb.addBox(-0.46f, 0.34f, -2.14f, 0.18f, 0.14f, 0.14f, 0.72f, 0.75f, 0.80f, MeshBuilder.MAT_CAR_PAINT)
    mb.addBox(0.46f, 0.34f, -2.14f, 0.18f, 0.14f, 0.14f, 0.72f, 0.75f, 0.80f, MeshBuilder.MAT_CAR_PAINT)

    return mb.build()
  }

  /**
   * Separate taillight bar so it can flare bright red when braking/reversing.
   */
  fun buildCarTaillights(): MeshData {
    val mb = MeshBuilder(256)
    mb.addBox(-0.66f, 0.66f, -2.12f, 0.52f, 0.15f, 0.08f, 1.0f, 0.14f, 0.14f, MeshBuilder.MAT_EMISSIVE)
    mb.addBox(0.66f, 0.66f, -2.12f, 0.52f, 0.15f, 0.08f, 1.0f, 0.14f, 0.14f, MeshBuilder.MAT_EMISSIVE)
    return mb.build()
  }

  /**
   * Twin boost flame cones shown behind exhausts while holding Nitro Boost.
   */
  fun buildBoostFlames(): MeshData {
    val mb = MeshBuilder(256)
    mb.addBox(-0.46f, 0.34f, -2.56f, 0.20f, 0.20f, 0.75f, 0.20f, 0.82f, 1.0f, MeshBuilder.MAT_EMISSIVE)
    mb.addBox(0.46f, 0.34f, -2.56f, 0.20f, 0.20f, 0.75f, 0.20f, 0.82f, 1.0f, MeshBuilder.MAT_EMISSIVE)
    mb.addBox(-0.46f, 0.34f, -2.36f, 0.12f, 0.12f, 0.42f, 1.0f, 0.94f, 0.62f, MeshBuilder.MAT_EMISSIVE)
    mb.addBox(0.46f, 0.34f, -2.36f, 0.12f, 0.12f, 0.42f, 1.0f, 0.94f, 0.62f, MeshBuilder.MAT_EMISSIVE)
    return mb.build()
  }

  /**
   * Ground headlight light pools projected ahead of the car at dusk & night.
   */
  fun buildHeadlightBeams(): MeshData {
    val mb = MeshBuilder(256)
    mb.addQuad(-2.6f, 0.09f, 14.5f, 0.1f, 0.09f, 14.5f, -0.35f, 0.09f, 2.3f, -0.95f, 0.09f, 2.3f, 0f, 1f, 0f, 1.0f, 0.94f, 0.72f, MeshBuilder.MAT_EMISSIVE)
    mb.addQuad(-0.1f, 0.09f, 14.5f, 2.6f, 0.09f, 14.5f, 0.95f, 0.09f, 2.3f, 0.35f, 0.09f, 2.3f, 0f, 1f, 0f, 1.0f, 0.94f, 0.72f, MeshBuilder.MAT_EMISSIVE)
    return mb.build()
  }

  fun buildWheel(): MeshData {
    val mb = MeshBuilder(1024)
    mb.addWheelCylinder(0f, 0f, 0f, 0.39f, 0.28f, 12, 0.12f, 0.13f, 0.15f, 0.80f, 0.84f, 0.90f)
    return mb.build()
  }

  /**
   * Articulated MainHero capsule character pieces (torso+head, left/right arm, left/right leg).
   */
  fun buildHeroBody(): MeshData {
    val mb = MeshBuilder(2048)
    // Contact shadow
    mb.addDisc(0f, 0.08f, 0f, 0.62f, 0.62f, 10, 0.05f, 0.06f, 0.10f, MeshBuilder.MAT_SHADOW)
    // Capsule torso (vibrant cobalt-teal jacket)
    mb.addCylinder(0f, 1.06f, 0f, 0.30f, 0.33f, 0.82f, 12, 0.12f, 0.56f, 0.88f, MeshBuilder.MAT_CAR_PAINT)
    // Crisp white belt/stripe
    mb.addCylinder(0f, 0.72f, 0f, 0.31f, 0.31f, 0.12f, 12, 0.95f, 0.96f, 0.98f)
    // Head
    mb.addCylinder(0f, 1.72f, 0f, 0.25f, 0.24f, 0.44f, 12, 0.95f, 0.80f, 0.68f)
    // Hair / cap dome
    mb.addCylinder(0f, 1.94f, -0.02f, 0.26f, 0.16f, 0.14f, 12, 0.18f, 0.20f, 0.26f)
    // Forward-facing visor/sunglasses so heading reads unmistakably (+Z)
    mb.addBox(0f, 1.75f, 0.22f, 0.38f, 0.12f, 0.12f, 0.08f, 0.12f, 0.20f, MeshBuilder.MAT_GLASS)
    // Small backpack (-Z)
    mb.addBox(0f, 1.12f, -0.34f, 0.40f, 0.52f, 0.22f, 0.95f, 0.62f, 0.14f)
    return mb.build()
  }

  fun buildHeroLimb(length: Float, radius: Float, r: Float, g: Float, b: Float): MeshData {
    val mb = MeshBuilder(512)
    // Pivots around top origin (0, 0, 0) swinging downward
    mb.addCylinder(0f, -length * 0.5f, 0f, radius * 0.9f, radius, length, 8, r, g, b)
    return mb.build()
  }
}
