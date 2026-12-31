package com.kevinthegreat.kevinsminigames.games.impl.ctf

import com.kevinthegreat.kevinsminigames.KevinsMinigames
import com.kevinthegreat.kevinsminigames.options.MapOptions
import net.minecraft.core.BlockPos
import net.minecraft.util.Mth
import net.minecraft.world.phys.Vec3
import kotlin.math.atan2

internal data class CtfMap(
    val slug: String,
    val name: String,
    val map: MapOptions,
    val blueSpawn: BlockPos,
    val redSpawn: BlockPos,
    val greenHome: BlockPos,
    val aquaHome: BlockPos,
    val magentaHome: BlockPos,
    val yellowHome: BlockPos,
    val blueDropoff: Vec3,
    val redDropoff: Vec3,
    val shops: List<Vec3>,
    val deathPlaneY: Int,
) {
    fun homeOf(type: FlagType) = when (type) {
        FlagType.GREEN -> greenHome
        FlagType.AQUA -> aquaHome
        FlagType.LIGHT_PURPLE -> magentaHome
        FlagType.YELLOW -> yellowHome
    }

    fun spawnYaw(spawn: BlockPos): Float {
        val centerX = (blueSpawn.x + redSpawn.x) / 2.0
        val centerZ = (blueSpawn.z + redSpawn.z) / 2.0
        val dx = centerX - (spawn.x + 0.5)
        val dz = centerZ - (spawn.z + 0.5)
        return Mth.wrapDegrees(Math.toDegrees(atan2(dz, dx)).toFloat() - 90f)
    }
}

internal object CtfMaps {
    private fun ctfMap(
        slug: String,
        name: String,
        origin: BlockPos,
        blueSpawn: BlockPos,
        redSpawn: BlockPos,
        greenHome: BlockPos,
        aquaHome: BlockPos,
        magentaHome: BlockPos,
        yellowHome: BlockPos,
        blueDropoff: Vec3,
        redDropoff: Vec3,
        shops: List<Vec3>,
        deathPlaneY: Int,
    ): CtfMap {
        val mapId = KevinsMinigames.id("ctf/$slug")
        return CtfMap(
            slug = slug,
            name = name,
            map = MapOptions(mapId, name, origin),
            blueSpawn = blueSpawn,
            redSpawn = redSpawn,
            greenHome = greenHome,
            aquaHome = aquaHome,
            magentaHome = magentaHome,
            yellowHome = yellowHome,
            blueDropoff = blueDropoff,
            redDropoff = redDropoff,
            shops = shops,
            deathPlaneY = deathPlaneY,
        )
    }

    val all: List<CtfMap> = listOf(
        ctfMap(
            slug = "orange_fort",
            name = "Orange Fort",
            origin = BlockPos(951, 85, 915),
            blueSpawn = BlockPos(1000, 99, 919),
            redSpawn = BlockPos(1000, 99, 1081),
            greenHome = BlockPos(1042, 100, 925),
            aquaHome = BlockPos(958, 100, 925),
            magentaHome = BlockPos(958, 100, 1075),
            yellowHome = BlockPos(1042, 100, 1075),
            blueDropoff = Vec3(1000.5, 100.0, 931.5),
            redDropoff = Vec3(1000.5, 100.0, 1069.5),
            shops = listOf(Vec3(992.5, 99.0, 937.5), Vec3(1008.5, 99.0, 1063.5)),
            deathPlaneY = 83,
        ),
        ctfMap(
            slug = "stygian",
            name = "Stygian",
            origin = BlockPos(1943, 97, 1967),
            blueSpawn = BlockPos(1946, 107, 2000),
            redSpawn = BlockPos(2054, 107, 2000),
            greenHome = BlockPos(1988, 110, 2011),
            aquaHome = BlockPos(2000, 105, 1971),
            magentaHome = BlockPos(2000, 105, 2029),
            yellowHome = BlockPos(2012, 110, 1989),
            blueDropoff = Vec3(1954.5, 104.0, 2000.5),
            redDropoff = Vec3(2046.5, 104.0, 2000.5),
            shops = listOf(Vec3(1946.5, 107.0, 1994.5), Vec3(2054.5, 107.0, 2006.5)),
            deathPlaneY = 97,
        ),
        ctfMap(
            slug = "tech",
            name = "Tech",
            origin = BlockPos(2977, 95, 2931),
            blueSpawn = BlockPos(3000, 107, 3066),
            redSpawn = BlockPos(3000, 107, 2934),
            greenHome = BlockPos(3021, 104, 3056),
            aquaHome = BlockPos(2979, 104, 3056),
            magentaHome = BlockPos(3021, 104, 2944),
            yellowHome = BlockPos(2979, 104, 2944),
            blueDropoff = Vec3(3000.5, 105.0, 3056.5),
            redDropoff = Vec3(3000.5, 105.0, 2944.5),
            shops = listOf(Vec3(2991.5, 104.0, 2938.5), Vec3(3009.5, 104.0, 3062.5)),
            deathPlaneY = 91,
        ),
        ctfMap(
            slug = "lokma",
            name = "Lokma",
            origin = BlockPos(3964, 97, 3925),
            blueSpawn = BlockPos(4000, 103, 4073),
            redSpawn = BlockPos(4000, 103, 3927),
            greenHome = BlockPos(4017, 102, 4048),
            aquaHome = BlockPos(3983, 102, 4048),
            magentaHome = BlockPos(4017, 102, 3952),
            yellowHome = BlockPos(3983, 102, 3952),
            blueDropoff = Vec3(4000.5, 102.0, 4062.5),
            redDropoff = Vec3(4000.5, 102.0, 3938.5),
            shops = listOf(Vec3(4000.5, 103.0, 3947.5), Vec3(4000.5, 103.0, 4053.5)),
            deathPlaneY = 90,
        ),
        ctfMap(
            slug = "gloom_castle",
            name = "Gloom Castle",
            origin = BlockPos(4966, 76, 4918),
            blueSpawn = BlockPos(5000, 92, 5071),
            redSpawn = BlockPos(5000, 92, 4929),
            greenHome = BlockPos(4985, 114, 5072),
            aquaHome = BlockPos(5015, 114, 5072),
            magentaHome = BlockPos(4985, 114, 4928),
            yellowHome = BlockPos(5015, 114, 4928),
            blueDropoff = Vec3(5000.5, 91.0, 5064.5),
            redDropoff = Vec3(5000.5, 91.0, 4936.5),
            shops = listOf(Vec3(4992.5, 91.0, 4929.5), Vec3(5008.5, 91.0, 5071.5)),
            deathPlaneY = 72,
        ),
        ctfMap(
            slug = "anubis",
            name = "Anubis",
            origin = BlockPos(5914, 89, 5966),
            blueSpawn = BlockPos(6083, 96, 6004),
            redSpawn = BlockPos(5917, 96, 5996),
            greenHome = BlockPos(6083, 109, 5968),
            aquaHome = BlockPos(6083, 104, 6005),
            magentaHome = BlockPos(5917, 104, 5995),
            yellowHome = BlockPos(5917, 109, 6032),
            blueDropoff = Vec3(6073.5, 96.0, 6004.5),
            redDropoff = Vec3(5927.5, 96.0, 5996.5),
            shops = listOf(Vec3(6083.5, 96.0, 5996.5), Vec3(5917.5, 96.0, 6004.5)),
            deathPlaneY = 83,
        ),
        ctfMap(
            slug = "forgotten_tomes",
            name = "Forgotten Tomes",
            origin = BlockPos(6939, 95, 6970),
            blueSpawn = BlockPos(7045, 100, 7000),
            redSpawn = BlockPos(6955, 100, 7000),
            greenHome = BlockPos(7057, 101, 6984),
            aquaHome = BlockPos(7057, 101, 7016),
            magentaHome = BlockPos(6943, 101, 6984),
            yellowHome = BlockPos(6943, 101, 7016),
            blueDropoff = Vec3(7054.5, 100.0, 7000.5),
            redDropoff = Vec3(6946.5, 100.0, 7000.5),
            shops = listOf(Vec3(6955.5, 100.0, 7004.5), Vec3(7045.5, 100.0, 6996.5)),
            deathPlaneY = 81,
        ),
        ctfMap(
            slug = "selva",
            name = "Selva",
            origin = BlockPos(7908, 72, 7934),
            blueSpawn = BlockPos(7934, 83, 8000),
            redSpawn = BlockPos(8066, 83, 8000),
            greenHome = BlockPos(7947, 82, 7947),
            aquaHome = BlockPos(7947, 82, 8053),
            magentaHome = BlockPos(8053, 82, 7947),
            yellowHome = BlockPos(8053, 82, 8053),
            blueDropoff = Vec3(7921.5, 87.0, 8000.5),
            redDropoff = Vec3(8079.5, 87.0, 8000.5),
            shops = listOf(Vec3(8061.5, 83.0, 7993.5), Vec3(7939.5, 83.0, 8007.5)),
            deathPlaneY = 59,
        ),
        ctfMap(
            slug = "ivory_crossings",
            name = "Ivory Crossings",
            origin = BlockPos(8935, 97, 8935),
            blueSpawn = BlockPos(9000, 115, 9054),
            redSpawn = BlockPos(9000, 115, 8946),
            greenHome = BlockPos(9040, 109, 9040),
            aquaHome = BlockPos(8960, 109, 9040),
            magentaHome = BlockPos(9040, 109, 8960),
            yellowHome = BlockPos(8960, 109, 8960),
            blueDropoff = Vec3(9000.5, 113.0, 9045.5),
            redDropoff = Vec3(9000.5, 113.0, 8955.5),
            shops = listOf(Vec3(8997.5, 115.0, 8945.5), Vec3(9003.5, 115.0, 9055.5)),
            deathPlaneY = 96,
        ),
    )
    private val bySlugMap = all.associateBy { it.slug }

    fun bySlug(slug: String) = bySlugMap.getValue(slug)
}
