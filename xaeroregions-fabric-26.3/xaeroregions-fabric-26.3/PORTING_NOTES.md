# Xaero Regions 1.0.8 -> Fabric 26.3 (unbuilt first pass)

Source: Xaero-Regions-main (NeoForge 1.21.1, Kotlin, MIT). Nothing here has been compiled: the sandbox had no
network, no JDK 25 and no 26.3 jars. Expect a first round of compile errors; most should be in the two Compat files.

## Build
1. JDK 25. Check https://fabricmc.net/develop and adjust gradle.properties / the Loom version in build.gradle.
2. `gradle wrapper --gradle-version latest` (Loom for 26.x needs a recent Gradle running on Java 25).
3. Put the Xaero's World Map 1.46.x Fabric 26.3 jar (and optionally Traveler's Titles) in `libs/`.
4. `./gradlew build`  -> build/libs/xaeroregions-fabric-26.3-1.0.8.jar

## What changed
| Area | NeoForge 1.21.1 | Fabric 26.3 |
|---|---|---|
| Entry | @Mod + event buses | ModInitializer + ClientModInitializer (Kotlin adapter) |
| Network | NeoForge registrar / PacketDistributor | PayloadTypeRegistry + Server/ClientPlayNetworking |
| Saved data | SavedData.Factory | SavedDataType + codec; id maps to the old `data/xaeroregions.dat` |
| NBT | getList/getCompound/putUUID | Optional-style getters, UUIDUtil.CODEC (same on-disk int array) |
| Permissions | player.hasPermissions(int) | player.permissions().hasPermission(Permissions.COMMANDS_*) |
| Game-mode event | PlayerChangeGameModeEvent | none on Fabric: grant is re-checked every 10 ticks and re-sent on change |
| Screen events | ScreenEvent.* | ScreenEvents.AFTER_INIT + afterExtract / allowMouseClick / allowKeyPress / remove |
| GUI drawing | GuiGraphics.drawString/fill | GuiGraphicsExtractor.text/fill, extractRenderState |
| Map buttons | vanilla Button widgets | drawn and hit-tested by hand (no widget-list API needed) |
| Region fill | RenderSystem + Tesselator triangles | scanline-rasterised into fill() spans (slower for huge regions) |
| HUD title | RegisterGuiLayersEvent | HudElementRegistry.addLast |
| Mixin | click/release/scroll/render/removed | only mouseDragged; the rest moved to Fabric events |

## Behaviour differences to know about
- Debug-screen (F3) check removed from the title overlay.
- Client-side gamemode-change resync removed (server polling covers permission changes).
- RegionSavedDataTest is in ../disabled-tests (it used the old SavedData save/load signatures).

## Needs the real World Map 1.46 jar (reflection, unverified)
XaeroMapAccess (GuiMap fields cameraX/cameraZ/scale/mouseBlockPosX/Z, getMapProcessor) and XaeroFogVisibility
(WorldMapSession, getMapTile/getMapChunk/regionExists/getLeafMapRegion). They fail soft (overlay just hides/logs)
if the names changed. Send me the jar and I will check them against the real classes.

## Unverified Minecraft/Fabric names (marked PORT-CHECK in code)
Identifier / ResourceKey.identifier(); Permissions.COMMANDS_*; SavedDataType constructor (null DataFixTypes);
Gui.setScreen; MouseButtonEvent/KeyEvent accessors; Screen.extractRenderState + AbstractWidget.extractRenderState;
HudElementRegistry/HudElement signature; ServerGamePacketListenerImpl.disconnect(Component); Window.guiScale/width/height.
