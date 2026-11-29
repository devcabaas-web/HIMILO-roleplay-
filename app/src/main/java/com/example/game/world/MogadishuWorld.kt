package com.example.game.world

import com.example.R
import com.example.game.graphics.MeshBuilder
import com.example.game.graphics.RenderContext
import com.example.game.math.ColliderAabb
import com.example.game.math.MathUtils
import kotlin.math.abs

data class WorldRect(val minX: Float, val maxX: Float, val minZ: Float, val maxZ: Float, val kind: Int)

private data class BuildingSpec(
  val cx: Float,
  val cz: Float,
  val widthX: Float,
  val depthZ: Float,
  val height: Float,
  val floors: Int,
  val style: Int, // 0 = coral limestone, 1 = whitewash, 2 = terracotta
  val hasColonnade: Boolean = false,
)

private data class MarketStallSpec(
  val cx: Float,
  val cz: Float,
  val widthX: Float,
  val depthZ: Float,
)

/**
 * Explorable Mogadishu-inspired coastal district ("Lido Corniche & Hamar Heritage Quarter")
 * featuring paved roads, coral-limestone civic architecture, a coastal stone archway,
 * market courtyard, palm boulevard, Lido sandy beach, and animated Indian Ocean shoreline.
 */
class MogadishuWorld {
  private val unitCube = MeshBuilder.createUnitCube()
  private val unitCylinder = MeshBuilder.createUnitCylinder(12)
  private val palmCanopy = MeshBuilder.createPalmCanopy(9)

  private val cityGroundMesh = MeshBuilder.createGroundPlane(150f, 260f, 36f, 64f)
  private val beachSlopeMesh =
    MeshBuilder.createBeachSlope(
      xStart = 24f,
      xEnd = 56f,
      zStart = -150f,
      zEnd = 150f,
      yStart = 0.14f,
      yEnd = -0.85f,
    )
  private val oceanMesh = MeshBuilder.createGroundPlane(240f, 360f, 18f, 28f)

  val colliders = ArrayList<ColliderAabb>(64)
  val minimapBuildings = ArrayList<WorldRect>(32)
  val minimapRoads = ArrayList<WorldRect>(12)

  private val buildings =
    listOf(
      // Governorate & Civic Hall (Coral Limestone with colonnade)
      BuildingSpec(cx = -26f, cz = -24f, widthX = 20f, depthZ = 22f, height = 14.5f, floors = 4, style = 0, hasColonnade = true),
      // Lido Coastal Hotel & Cafe (Whitewashed coastal facade)
      BuildingSpec(cx = -26f, cz = 24f, widthX = 18f, depthZ = 22f, height = 11.5f, floors = 3, style = 1, hasColonnade = true),
      // Hamar Old Quarter Residences & Shops
      BuildingSpec(cx = -26f, cz = -74f, widthX = 18f, depthZ = 24f, height = 10.5f, floors = 3, style = 2),
      BuildingSpec(cx = -26f, cz = 74f, widthX = 18f, depthZ = 24f, height = 12.0f, floors = 3, style = 0),
      BuildingSpec(cx = -64f, cz = -24f, widthX = 22f, depthZ = 20f, height = 13.0f, floors = 3, style = 1),
      BuildingSpec(cx = -64f, cz = -74f, widthX = 22f, depthZ = 22f, height = 16.0f, floors = 4, style = 0),
      BuildingSpec(cx = -64f, cz = 74f, widthX = 20f, depthZ = 22f, height = 11.0f, floors = 3, style = 2),
      // West Quarter Civic Tower & Apartments
      BuildingSpec(cx = -100f, cz = -24f, widthX = 18f, depthZ = 22f, height = 18.0f, floors = 5, style = 0),
      BuildingSpec(cx = -100f, cz = 24f, widthX = 18f, depthZ = 22f, height = 12.5f, floors = 3, style = 1),
      BuildingSpec(cx = -100f, cz = -74f, widthX = 18f, depthZ = 20f, height = 10.0f, floors = 2, style = 2),
      BuildingSpec(cx = -100f, cz = 74f, widthX = 18f, depthZ = 20f, height = 14.0f, floors = 4, style = 0),
    )

  private val marketStalls =
    listOf(
      MarketStallSpec(cx = -56f, cz = 18f, widthX = 4.6f, depthZ = 3.2f),
      MarketStallSpec(cx = -67f, cz = 18f, widthX = 4.6f, depthZ = 3.2f),
      MarketStallSpec(cx = -56f, cz = 30f, widthX = 4.6f, depthZ = 3.2f),
      MarketStallSpec(cx = -67f, cz = 30f, widthX = 4.6f, depthZ = 3.2f),
    )

  private val palmPositions =
    listOf(
      // Coastal Lido Corniche palms
      Pair(20.8f, -84f),
      Pair(20.8f, -60f),
      Pair(20.8f, -34f),
      Pair(20.8f, -14f),
      Pair(20.8f, 14f),
      Pair(20.8f, 34f),
      Pair(20.8f, 60f),
      Pair(20.8f, 84f),
      // Western boulevard median & plaza palms
      Pair(2.4f, -72f),
      Pair(2.4f, -30f),
      Pair(2.4f, 30f),
      Pair(2.4f, 72f),
      Pair(-14f, -9f),
      Pair(-14f, 9f),
      Pair(-46f, 24f),
      Pair(-78f, 24f),
    )

  private val lampPositions =
    listOf(
      Pair(3.5f, -90f),
      Pair(3.5f, -62f),
      Pair(3.5f, -32f),
      Pair(3.5f, -12f),
      Pair(3.5f, 12f),
      Pair(3.5f, 32f),
      Pair(3.5f, 62f),
      Pair(3.5f, 90f),
      Pair(19.6f, -75f),
      Pair(19.6f, -22f),
      Pair(19.6f, 22f),
      Pair(19.6f, 75f),
    )

  init {
    buildCollidersAndMinimap()
  }

  private fun buildCollidersAndMinimap() {
    // Buildings
    for (b in buildings) {
      val hx = b.widthX * 0.5f
      val hz = b.depthZ * 0.5f
      colliders.add(
        ColliderAabb(
          minX = b.cx - hx,
          maxX = b.cx + hx,
          minY = 0f,
          maxY = b.height,
          minZ = b.cz - hz,
          maxZ = b.cz + hz,
          blocksCamera = true,
        )
      )
      minimapBuildings.add(WorldRect(b.cx - hx, b.cx + hx, b.cz - hz, b.cz + hz, b.style))
    }

    // Coastal Triumphal Archway pillars at (x = -4.5, z = -6.2 and z = +6.2)
    colliders.add(ColliderAabb(-6.2f, -2.8f, 0f, 8.8f, -7.8f, -4.6f, blocksCamera = true))
    colliders.add(ColliderAabb(-6.2f, -2.8f, 0f, 8.8f, 4.6f, 7.8f, blocksCamera = true))
    minimapBuildings.add(WorldRect(-6.2f, -2.8f, -7.8f, -4.6f, 0))
    minimapBuildings.add(WorldRect(-6.2f, -2.8f, 4.6f, 7.8f, 0))

    // Market stall table colliders (low height so camera stays free)
    for (s in marketStalls) {
      colliders.add(
        ColliderAabb(
          minX = s.cx - s.widthX * 0.45f,
          maxX = s.cx + s.widthX * 0.45f,
          minY = 0f,
          maxY = 2.8f,
          minZ = s.cz - s.depthZ * 0.45f,
          maxZ = s.cz + s.depthZ * 0.45f,
          blocksCamera = false,
        )
      )
      minimapBuildings.add(
        WorldRect(
          s.cx - s.widthX * 0.45f,
          s.cx + s.widthX * 0.45f,
          s.cz - s.depthZ * 0.45f,
          s.cz + s.depthZ * 0.45f,
          2,
        )
      )
    }

    // Palm trunk colliders
    for ((px, pz) in palmPositions) {
      colliders.add(
        ColliderAabb(
          minX = px - 0.35f,
          maxX = px + 0.35f,
          minY = 0f,
          maxY = 6.5f,
          minZ = pz - 0.35f,
          maxZ = pz + 0.35f,
          blocksCamera = false,
        )
      )
    }

    // Road geometry for minimap
    // Main Lido Corniche N-S avenue
    minimapRoads.add(WorldRect(4.5f, 18.5f, -120f, 120f, 0))
    // West parallel street
    minimapRoads.add(WorldRect(-88f, -76f, -110f, 110f, 0))
    // Central Heritage Plaza avenue
    minimapRoads.add(WorldRect(-115f, 18.5f, -5.5f, 5.5f, 0))
    // North & South cross streets
    minimapRoads.add(WorldRect(-115f, 18.5f, -54f, -43f, 0))
    minimapRoads.add(WorldRect(-115f, 18.5f, 43f, 54f, 0))
  }

  fun getGroundHeight(x: Float, z: Float): Float {
    // Raised Heritage Plaza / sidewalks at y = 0.14f, paved asphalt roadbed at y = 0.17f
    if (x <= 24f) {
      val onMainRoad = x in 4.5f..18.5f
      val onCrossRoad =
        x in -115f..18.5f && (z in -5.5f..5.5f || z in -54f..-43f || z in 43f..54f)
      val onWestRoad = x in -88f..-76f && z in -110f..110f
      return if (onMainRoad || onCrossRoad || onWestRoad) 0.17f else 0.14f
    }
    // Lido beach slope toward Indian Ocean
    val t = MathUtils.clamp((x - 24f) / (56f - 24f), 0f, 1f)
    return MathUtils.lerp(0.14f, -0.85f, t)
  }

  fun clampToPlayableBounds(pos: com.example.game.math.Vec3, margin: Float = 0.5f) {
    pos.x = MathUtils.clamp(pos.x, -116f + margin, 44.5f - margin)
    pos.z = MathUtils.clamp(pos.z, -114f + margin, 114f - margin)
  }

  fun getZoneNameResId(x: Float, z: Float): Int =
    when {
      x > 22f -> R.string.zone_beach
      x in -80f..-42f && z in 10f..40f -> R.string.zone_market
      x in -38f..4f && z in -18f..18f -> R.string.zone_plaza
      else -> R.string.zone_corniche
    }

  fun render(ctx: RenderContext, camX: Float, camZ: Float) {
    val tex = ctx.textures
    val maxDist = ctx.graphicsConfig.drawDistance + 40f

    // 1. Ground & Beach & Ocean (skip in shadow pass to avoid self-shadow acne)
    if (!ctx.isShadowPass) {
      // City base sandstone ground (top at y = 0.14f)
      ctx.setModelTransform(-51f, 0.14f, 0f)
      ctx.drawMesh(
        cityGroundMesh,
        textureId = tex.sidewalkPaver,
        r = 0.94f,
        g = 0.90f,
        b = 0.82f,
        roughness = 0.88f,
      )

      // Lido Beach sand slope
      ctx.setIdentityModel()
      ctx.drawMesh(
        beachSlopeMesh,
        textureId = tex.beachSand,
        r = 1.0f,
        g = 0.96f,
        b = 0.88f,
        roughness = 0.92f,
      )

      // Indian Ocean surface
      ctx.setModelTransform(162f, -0.46f, 0f)
      ctx.drawMesh(
        oceanMesh,
        textureId = tex.oceanWater,
        r = 0.95f,
        g = 0.98f,
        b = 1.0f,
        roughness = 0.14f,
        metallic = 0.12f,
        isWater = true,
      )

      // Paved asphalt avenues
      renderRoads(ctx)
    }

    // 2. Coastal Promenade Retaining Wall & Balustrade
    ctx.drawBox(unitCube, 23.4f, 0.39f, 0f, 1.0f, 0.50f, 240f, tex.coralLimestone, 0.92f, 0.88f, 0.80f, 0.85f, uvScaleX = 1f, uvScaleY = 60f)

    // 3. Mogadishu Landmark Coastal Archway
    renderCoastalArchway(ctx)

    // 4. City Buildings
    for (b in buildings) {
      val dx = b.cx - camX
      val dz = b.cz - camZ
      if (!ctx.isShadowPass && dx * dx + dz * dz > maxDist * maxDist) continue
      renderBuilding(ctx, b)
    }

    // 5. Benadir Market Courtyard Stalls & Crates
    for (s in marketStalls) {
      val dx = s.cx - camX
      val dz = s.cz - camZ
      if (!ctx.isShadowPass && dx * dx + dz * dz > maxDist * maxDist) continue
      renderMarketStall(ctx, s)
    }

    // 6. Palm Trees
    for ((px, pz) in palmPositions) {
      val dx = px - camX
      val dz = pz - camZ
      if (!ctx.isShadowPass && dx * dx + dz * dz > maxDist * maxDist) continue
      renderPalmTree(ctx, px, pz)
    }

    // 7. Street Lamps (medium & high detail)
    if (ctx.graphicsConfig.highDetailProps) {
      for ((lx, lz) in lampPositions) {
        val dx = lx - camX
        val dz = lz - camZ
        if (!ctx.isShadowPass && dx * dx + dz * dz > maxDist * maxDist) continue
        renderStreetLamp(ctx, lx, lz)
      }
    }
  }

  private fun renderRoads(ctx: RenderContext) {
    val tex = ctx.textures
    // Main Lido Corniche N-S Avenue (top at y = 0.17f)
    ctx.drawBox(unitCube, 11.5f, 0.155f, 0f, 14f, 0.03f, 240f, tex.asphaltRoad, 1f, 1f, 1f, 0.82f, uvScaleX = 3f, uvScaleY = 48f)
    // West Avenue
    ctx.drawBox(unitCube, -82f, 0.155f, 0f, 12f, 0.03f, 220f, tex.asphaltRoad, 1f, 1f, 1f, 0.82f, uvScaleX = 2.5f, uvScaleY = 44f)
    // Cross Avenues
    ctx.drawBox(unitCube, -48f, 0.158f, 0f, 134f, 0.03f, 11f, tex.asphaltRoad, 1f, 1f, 1f, 0.82f, uvScaleX = 26f, uvScaleY = 2.5f)
    ctx.drawBox(unitCube, -48f, 0.158f, -48.5f, 134f, 0.03f, 11f, tex.asphaltRoad, 1f, 1f, 1f, 0.82f, uvScaleX = 26f, uvScaleY = 2.5f)
    ctx.drawBox(unitCube, -48f, 0.158f, 48.5f, 134f, 0.03f, 11f, tex.asphaltRoad, 1f, 1f, 1f, 0.82f, uvScaleX = 26f, uvScaleY = 2.5f)

    // Crisp dashed center lane markings along Corniche
    var z = -108f
    while (z <= 108f) {
      if (abs(z) > 7f && abs(z - 48.5f) > 7f && abs(z + 48.5f) > 7f) {
        ctx.drawBox(unitCube, 11.5f, 0.175f, z, 0.24f, 0.01f, 3.6f, tex.solidWhite, 0.94f, 0.93f, 0.88f, 0.7f)
      }
      z += 8f
    }

    // Coastal curbs
    ctx.drawBox(unitCube, 4.3f, 0.22f, 0f, 0.45f, 0.16f, 240f, tex.coralLimestone, 0.92f, 0.88f, 0.80f, 0.85f)
    ctx.drawBox(unitCube, 18.7f, 0.22f, 0f, 0.45f, 0.16f, 240f, tex.coralLimestone, 0.92f, 0.88f, 0.80f, 0.85f)
  }

  private fun renderCoastalArchway(ctx: RenderContext) {
    val tex = ctx.textures
    // Left & Right Stone Pillars
    ctx.drawBox(unitCube, -4.5f, 4.2f, -6.2f, 3.0f, 8.4f, 3.0f, tex.coralLimestone, 0.96f, 0.90f, 0.78f, 0.85f, uvScaleX = 1.5f, uvScaleY = 3.5f)
    ctx.drawBox(unitCube, -4.5f, 4.2f, 6.2f, 3.0f, 8.4f, 3.0f, tex.coralLimestone, 0.96f, 0.90f, 0.78f, 0.85f, uvScaleX = 1.5f, uvScaleY = 3.5f)
    // Plinth bases
    ctx.drawBox(unitCube, -4.5f, 0.55f, -6.2f, 3.6f, 1.1f, 3.6f, tex.terracottaPlaster, 0.92f, 0.80f, 0.68f, 0.88f)
    ctx.drawBox(unitCube, -4.5f, 0.55f, 6.2f, 3.6f, 1.1f, 3.6f, tex.terracottaPlaster, 0.92f, 0.80f, 0.68f, 0.88f)
    // Upper entablature & cornice
    ctx.drawBox(unitCube, -4.5f, 8.8f, 0f, 3.2f, 2.2f, 16.0f, tex.coralLimestone, 0.98f, 0.92f, 0.82f, 0.84f, uvScaleX = 2f, uvScaleY = 1.2f)
    ctx.drawBox(unitCube, -4.5f, 10.1f, 0f, 3.8f, 0.65f, 16.8f, tex.terracottaPlaster, 0.92f, 0.78f, 0.64f, 0.86f)
    // Stepped arch shoulder blocks
    ctx.drawBox(unitCube, -4.5f, 7.1f, -4.2f, 2.8f, 1.4f, 1.6f, tex.coralLimestone, 0.95f, 0.89f, 0.76f, 0.85f)
    ctx.drawBox(unitCube, -4.5f, 7.1f, 4.2f, 2.8f, 1.4f, 1.6f, tex.coralLimestone, 0.95f, 0.89f, 0.76f, 0.85f)
  }

  private fun renderBuilding(ctx: RenderContext, b: BuildingSpec) {
    val tex = ctx.textures
    val wallTex =
      when (b.style) {
        0 -> tex.coralLimestone
        1 -> tex.whitewashPlaster
        else -> tex.terracottaPlaster
      }

    // Main architectural mass
    ctx.drawBox(
      unitCube,
      b.cx,
      b.height * 0.5f,
      b.cz,
      b.widthX,
      b.height,
      b.depthZ,
      wallTex,
      roughness = 0.85f,
      uvScaleX = b.widthX * 0.16f,
      uvScaleY = b.height * 0.22f,
    )

    // Roof parapet trim
    ctx.drawBox(
      unitCube,
      b.cx,
      b.height + 0.35f,
      b.cz,
      b.widthX + 0.5f,
      0.7f,
      b.depthZ + 0.5f,
      tex.coralLimestone,
      0.88f,
      0.80f,
      0.68f,
      0.85f,
    )

    if (ctx.isShadowPass) return

    // Floor window bands (recessed reflective dark glass strips)
    val floorHeight = b.height / b.floors
    for (f in 0 until b.floors) {
      if (f == 0 && b.hasColonnade) continue
      val wy = floorHeight * (f + 0.58f)
      // East & West window bands
      ctx.drawBox(
        unitCube,
        b.cx,
        wy,
        b.cz,
        b.widthX + 0.08f,
        1.45f,
        b.depthZ - 2.6f,
        tex.darkGlass,
        roughness = 0.14f,
        metallic = 0.25f,
        uvScaleX = 3f,
        uvScaleY = 1f,
      )
      // North & South window bands
      ctx.drawBox(
        unitCube,
        b.cx,
        wy,
        b.cz,
        b.widthX - 2.6f,
        1.45f,
        b.depthZ + 0.08f,
        tex.darkGlass,
        roughness = 0.14f,
        metallic = 0.25f,
        uvScaleX = 3f,
        uvScaleY = 1f,
      )
    }

    // Ground-floor shaded colonnade & veranda on civic/hotel buildings
    if (b.hasColonnade) {
      val porchX = b.cx + b.widthX * 0.5f + 1.1f
      ctx.drawBox(unitCube, porchX, 3.65f, b.cz, 2.4f, 0.45f, b.depthZ, wallTex, roughness = 0.85f)
      val colCount = 4
      for (i in 0 until colCount) {
        val t = i.toFloat() / (colCount - 1) - 0.5f
        val cz = b.cz + t * (b.depthZ - 2.4f)
        ctx.drawBox(unitCube, porchX + 0.7f, 1.8f, cz, 0.65f, 3.6f, 0.65f, tex.coralLimestone, roughness = 0.84f)
      }
    }

    // Rooftop water tank / AC equipment on High/Medium settings
    if (ctx.graphicsConfig.highDetailProps) {
      ctx.drawBox(unitCube, b.cx - b.widthX * 0.22f, b.height + 1.15f, b.cz + b.depthZ * 0.2f, 2.2f, 1.3f, 2.2f, tex.whitewashPlaster, 0.82f, 0.82f, 0.84f, 0.6f)
    }
  }

  private fun renderMarketStall(ctx: RenderContext, s: MarketStallSpec) {
    val tex = ctx.textures
    // Wooden/stone counter base
    ctx.drawBox(unitCube, s.cx, 0.55f, s.cz, s.widthX, 1.1f, s.depthZ, tex.terracottaPlaster, 0.85f, 0.72f, 0.58f, 0.85f)
    // Corner posts
    val px = s.widthX * 0.44f
    val pz = s.depthZ * 0.44f
    ctx.drawBox(unitCube, s.cx - px, 1.45f, s.cz - pz, 0.14f, 2.9f, 0.14f, tex.palmBark, 0.8f, 0.65f, 0.5f, 0.9f)
    ctx.drawBox(unitCube, s.cx + px, 1.45f, s.cz - pz, 0.14f, 2.9f, 0.14f, tex.palmBark, 0.8f, 0.65f, 0.5f, 0.9f)
    ctx.drawBox(unitCube, s.cx - px, 1.45f, s.cz + pz, 0.14f, 2.9f, 0.14f, tex.palmBark, 0.8f, 0.65f, 0.5f, 0.9f)
    ctx.drawBox(unitCube, s.cx + px, 1.45f, s.cz + pz, 0.14f, 2.9f, 0.14f, tex.palmBark, 0.8f, 0.65f, 0.5f, 0.9f)
    // Striped canvas awning
    ctx.drawBox(unitCube, s.cx, 2.92f, s.cz, s.widthX + 0.5f, 0.14f, s.depthZ + 0.5f, tex.marketCanopy, 1f, 1f, 1f, 0.92f, uvScaleX = 2f, uvScaleY = 1.5f)
  }

  private fun renderPalmTree(ctx: RenderContext, x: Float, z: Float) {
    val tex = ctx.textures
    val baseY = getGroundHeight(x, z)
    // Slightly curved multi-segment trunk for realistic coastal palm look
    ctx.setModelTransform(x, baseY, z, rollDeg = -2.5f, sx = 0.24f, sy = 3.2f, sz = 0.24f)
    ctx.drawMesh(unitCylinder, textureId = tex.palmBark, roughness = 0.92f)
    ctx.setModelTransform(x + 0.14f, baseY + 3.1f, z, rollDeg = -5.5f, sx = 0.19f, sy = 3.1f, sz = 0.19f)
    ctx.drawMesh(unitCylinder, textureId = tex.palmBark, roughness = 0.92f)

    // Frond crown
    ctx.setModelTransform(x + 0.42f, baseY + 6.0f, z)
    ctx.drawMesh(palmCanopy, textureId = tex.palmFrond, roughness = 0.78f)
  }

  private fun renderStreetLamp(ctx: RenderContext, x: Float, z: Float) {
    val tex = ctx.textures
    ctx.setModelTransform(x, 0.1f, z, sx = 0.11f, sy = 5.4f, sz = 0.11f)
    ctx.drawMesh(unitCylinder, textureId = tex.solidWhite, r = 0.25f, g = 0.28f, b = 0.30f, roughness = 0.45f, metallic = 0.6f)
    val armDir = if (x < 10f) 0.75f else -0.75f
    ctx.drawBox(unitCube, x + armDir, 5.45f, z, 1.5f, 0.12f, 0.14f, tex.solidWhite, 0.26f, 0.29f, 0.31f, 0.45f, 0.6f)
    ctx.drawBox(unitCube, x + armDir * 1.6f, 5.34f, z, 0.42f, 0.12f, 0.24f, tex.solidWhite, 1f, 0.95f, 0.82f, 0.2f, emissiveR = 0.35f, emissiveG = 0.32f, emissiveB = 0.22f)
  }

  fun release() {
    unitCube.release()
    unitCylinder.release()
    palmCanopy.release()
    cityGroundMesh.release()
    beachSlopeMesh.release()
    oceanMesh.release()
  }
}
