package com.example.xaeroregions.client

import com.example.xaeroregions.XaeroRegionsMod
import com.example.xaeroregions.common.region.ChunkKey
import com.example.xaeroregions.common.region.ChunkVisibility
import java.lang.reflect.Method
import java.util.concurrent.ConcurrentHashMap

object XaeroFogVisibility : ChunkVisibility {
    private const val NEGATIVE_CACHE_MS = 1000L
    private const val MAX_CACHE_ENTRIES = 100_000
    private val visibilityCache = ConcurrentHashMap<ChunkKey, VisibilityEntry>()
    private val methodCache = ConcurrentHashMap<MethodKey, Method>()
    @Volatile private var loggedReflectionFailure = false

    override fun isExplored(dimension: String, chunkX: Int, chunkZ: Int): Boolean {
        val key = ChunkKey(dimension, chunkX, chunkZ)
        val now = System.currentTimeMillis()
        visibilityCache[key]?.let { cached ->
            if (cached.explored || now - cached.checkedAt < NEGATIVE_CACHE_MS) return cached.explored
        }
        val explored = runCatching { lookupExplored(dimension, chunkX, chunkZ) }.getOrElse {
            if (!loggedReflectionFailure) {
                loggedReflectionFailure = true
                XaeroRegionsMod.LOGGER.warn("Xaero map exploration lookup failed; region overlay will only use cached visible chunks.", it)
            }
            false
        }
        if (visibilityCache.containsKey(key) || visibilityCache.size < MAX_CACHE_ENTRIES) {
            visibilityCache[key] = VisibilityEntry(explored, now)
        }
        return explored
    }

    private fun lookupExplored(dimension: String, chunkX: Int, chunkZ: Int): Boolean {
        val sessionClass = Class.forName("xaero.map.WorldMapSession")
        val session = cachedMethod(sessionClass, "getCurrentSession").invoke(null) ?: return false
        val processor = invokeNoArgs(session, "getMapProcessor") ?: return false
        val currentDimension = ClientDimensionMatcher.currentLevelDimension() ?: ClientDimensionMatcher.normalize(
            invokeNoArgs(processor, "getCurrentDimension") as? String
                ?: invokeNoArgs(processor, "getCurrentDimId") as? String,
        )
        if (!ClientDimensionMatcher.matches(dimension, currentDimension)) return false
        val caveLayer = invokeNoArgs(processor, "getCurrentCaveLayer") as? Int ?: return false
        return liveTileExplored(processor, caveLayer, chunkX, chunkZ) ||
            loadedChunkExplored(processor, caveLayer, chunkX, chunkZ) ||
            savedRegionExplored(processor, caveLayer, chunkX, chunkZ)
    }

    private fun liveTileExplored(processor: Any, caveLayer: Int, chunkX: Int, chunkZ: Int): Boolean {
        val tile = cachedMethod(processor.javaClass, "getMapTile", INT, INT, INT)
            .invoke(processor, caveLayer, chunkX, chunkZ) ?: return false
        val loaded = invokeNoArgs(tile, "isLoaded") as? Boolean ?: false
        val written = invokeNoArgs(tile, "wasWrittenOnce") as? Boolean ?: false
        return written || loaded
    }

    private fun loadedChunkExplored(processor: Any, caveLayer: Int, chunkX: Int, chunkZ: Int): Boolean {
        val tileChunk = cachedMethod(processor.javaClass, "getMapChunk", INT, INT, INT)
            .invoke(processor, caveLayer, chunkX shr 2, chunkZ shr 2) ?: return false
        val hasTerrain = invokeNoArgs(tileChunk, "hasHadTerrain") as? Boolean ?: false
        val loadState = (invokeNoArgs(tileChunk, "getLoadState") as? Number)?.toInt() ?: 0
        return hasTerrain && loadState >= 2
    }

    private fun savedRegionExplored(processor: Any, caveLayer: Int, chunkX: Int, chunkZ: Int): Boolean {
        val regionX = chunkX shr 5
        val regionZ = chunkZ shr 5
        val exists = cachedMethod(processor.javaClass, "regionExists", INT, INT, INT)
            .invoke(processor, caveLayer, regionX, regionZ) as? Boolean ?: false
        if (!exists) return false
        val region = cachedMethod(processor.javaClass, "getLeafMapRegion", INT, INT, INT, BOOLEAN)
            .invoke(processor, caveLayer, regionX, regionZ, true) ?: return false
        val hasTerrain = invokeNoArgs(region, "hasHadTerrain") as? Boolean ?: false
        val loadState = (invokeNoArgs(region, "getLoadState") as? Number)?.toInt() ?: 0
        val metaLoaded = runCatching { invokeNoArgs(region, "isMetaLoaded") as? Boolean ?: false }.getOrDefault(false)
        return hasTerrain && (metaLoaded || loadState >= 2 || exists)
    }

    private fun invokeNoArgs(target: Any, name: String): Any? = cachedMethod(target.javaClass, name).invoke(target)

    private fun cachedMethod(type: Class<*>, name: String, vararg parameters: Class<*>): Method =
        methodCache.computeIfAbsent(MethodKey(type, name, parameters.toList())) {
            type.getMethod(name, *parameters)
        }

    private data class VisibilityEntry(val explored: Boolean, val checkedAt: Long)
    private data class MethodKey(val owner: Class<*>, val name: String, val parameters: List<Class<*>>)

    private val INT: Class<*> = Int::class.javaPrimitiveType!!
    private val BOOLEAN: Class<*> = Boolean::class.javaPrimitiveType!!
}
