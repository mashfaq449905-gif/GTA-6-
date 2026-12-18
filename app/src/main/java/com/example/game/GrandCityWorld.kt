package com.example.game

import kotlin.math.abs
import kotlin.random.Random

/**
 * Generates the Grand City layout faithfully adapted from GrandCity6:
 * - Wide ground plane (-120..120 in X, -70..300 in Z)
 * - Central boulevard road (width 12, extending past all 60 buildings)
 * - 60 architectural city buildings (30 left, 30 right) with varied heights & palettes
 * - 30 stylized trees placed cleanly outside road and building footprints
 * - Streetlamps along both curbs for sunset & night atmosphere
 */
object GrandCityWorld {
  const val WORLD_MIN_X = -85f
  const val WORLD_MAX_X = 85f
  const val WORLD_MIN_Z = -58f
  const val WORLD_MAX_Z = 278f

  const val ROAD_WIDTH = 12f
  const val ROAD_HALF_WIDTH = ROAD_WIDTH / 2f
  const val ROAD_MIN_Z = -56f
  const val ROAD_MAX_Z = 276f
  const val SIDEWALK_WIDTH = 3.2f

  const val HERO_START_X = 2f
  const val HERO_START_Z = 0f
  const val CAR_START_X = -3f
  const val CAR_START_Z = 0f

  private val facadePalette =
    arrayOf(
      floatArrayOf(0.89f, 0.87f, 0.82f), // Warm limestone
      floatArrayOf(0.76f, 0.82f, 0.87f), // Coastal glass slate
      floatArrayOf(0.88f, 0.77f, 0.68f), // Sandstone
      floatArrayOf(0.62f, 0.72f, 0.78f), // Steel blue
      floatArrayOf(0.92f, 0.84f, 0.76f), // Cream stucco
      floatArrayOf(0.78f, 0.60f, 0.52f), // Terracotta
      floatArrayOf(0.56f, 0.67f, 0.69f), // Modern teal concrete
      floatArrayOf(0.74f, 0.76f, 0.80f), // Mist concrete
    )

  private val accentPalette =
    arrayOf(
      floatArrayOf(0.30f, 0.36f, 0.44f),
      floatArrayOf(0.22f, 0.31f, 0.42f),
      floatArrayOf(0.45f, 0.34f, 0.28f),
      floatArrayOf(0.20f, 0.28f, 0.34f),
    )

  val buildings: List<BuildingDef> by lazy { buildCityBuildings() }
  val trees: List<TreeDef> by lazy { buildCityTrees() }
  val streetLamps: List<StreetLampDef> by lazy { buildStreetLamps() }

  private fun buildCityBuildings(): List<BuildingDef> {
    val rng = Random(6062026)
    val list = ArrayList<BuildingDef>(60)

    // 60 buildings: 30 on each side of the main boulevard with crisp spacing and cross-avenues
    for (i in 0 until 60) {
      val side = if (i % 2 == 0) -1f else 1f
      val rowIndex = i / 2 // 0..29
      val extraBlockGap = (rowIndex / 5) * 3.5f // small cross-plaza every 5 buildings
      val z = -22f + rowIndex * 9.8f + extraBlockGap

      val width = 7.6f + rng.nextFloat() * 1.4f
      val depth = 7.4f + rng.nextFloat() * 1.3f
      // Dramatic skyline rhythm: taller towers near downtown center & end of avenue
      val skylineFactor =
        when {
          rowIndex in 6..12 -> 1.65f
          rowIndex in 18..24 -> 1.45f
          else -> 1.0f
        }
      val height = (7.5f + rng.nextFloat() * 12.5f) * skylineFactor
      val x = side * (ROAD_HALF_WIDTH + SIDEWALK_WIDTH + width * 0.5f + 0.6f + rng.nextFloat() * 1.4f)

      val c = facadePalette[(i * 3 + rng.nextInt(facadePalette.size)) % facadePalette.size]
      val a = accentPalette[rng.nextInt(accentPalette.size)]
      list.add(
        BuildingDef(
          x = x,
          z = z,
          width = width,
          height = height,
          depth = depth,
          colorR = c[0],
          colorG = c[1],
          colorB = c[2],
          accentR = a[0],
          accentG = a[1],
          accentB = a[2],
          hasRoofTower = height > 13f || rng.nextFloat() > 0.55f,
          styleSeed = i * 17 + 5,
        )
      )
    }
    return list
  }

  private fun buildCityTrees(): List<TreeDef> {
    val rng = Random(3030)
    val list = ArrayList<TreeDef>(30)

    // 16 boulevard sidewalk planter trees + 14 outer park trees
    var attempts = 0
    while (list.size < 16 && attempts < 200) {
      attempts++
      val idx = list.size
      val side = if (idx % 2 == 0) -1f else 1f
      val z = -34f + idx * 17.5f + rng.nextFloat() * 3.5f
      val x = side * (ROAD_HALF_WIDTH + 2.0f)
      if (!isOverlappingBuilding(x, z, 1.3f)) {
        list.add(
          TreeDef(
            x = x,
            z = z,
            trunkHeight = 2.0f + rng.nextFloat() * 0.7f,
            canopyScale = 0.9f + rng.nextFloat() * 0.3f,
            hueShift = rng.nextFloat() * 0.14f - 0.07f,
          )
        )
      }
    }

    attempts = 0
    while (list.size < 30 && attempts < 400) {
      attempts++
      val side = if (rng.nextBoolean()) 1f else -1f
      val x = side * (25f + rng.nextFloat() * 30f)
      val z = -42f + rng.nextFloat() * 290f
      if (!isOverlappingBuilding(x, z, 2.2f) && abs(x) > ROAD_HALF_WIDTH + 4f) {
        list.add(
          TreeDef(
            x = x,
            z = z,
            trunkHeight = 2.2f + rng.nextFloat() * 1.4f,
            canopyScale = 1.0f + rng.nextFloat() * 0.55f,
            hueShift = rng.nextFloat() * 0.18f - 0.09f,
          )
        )
      }
    }

    return list
  }

  private fun buildStreetLamps(): List<StreetLampDef> {
    val list = ArrayList<StreetLampDef>(32)
    var z = -36f
    while (z <= 264f) {
      list.add(StreetLampDef(x = -(ROAD_HALF_WIDTH + 0.75f), z = z, armDir = 1f))
      list.add(StreetLampDef(x = ROAD_HALF_WIDTH + 0.75f, z = z, armDir = -1f))
      z += 20f
    }
    return list
  }

  private fun isOverlappingBuilding(x: Float, z: Float, margin: Float): Boolean {
    for (b in buildings) {
      val hw = b.width * 0.5f + margin
      val hd = b.depth * 0.5f + margin
      if (x > b.x - hw && x < b.x + hw && z > b.z - hd && z < b.z + hd) {
        return true
      }
    }
    return false
  }
}
