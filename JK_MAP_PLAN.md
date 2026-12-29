# Jammu & Kashmir map: plan and Stage 1 report

## What exists (from the source)
- Engine: native Android, Kotlin, custom OpenGL ES 2.0 renderer; menus and HUD in Jetpack Compose.
- World size: hand-built core of 430 x 430 m inside a streamed world of about 8.2 x 8.2 km.
- Terrain: a height function (WorldData / OuterWorld) sampled by both meshes and physics.
- Chunks: 215 m, mesh resolution 12 / 18 / 22 by graphics setting, built on a worker thread.
- Collision: axis-aligned boxes, Town footprints and tree circles.
- Vehicle physics: custom arcade model in GameSimulation (grip-limited steering, lean, slopes, jumps).
- Traffic: fixed waypoint loops. Pedestrians: fixed walking segments.
- Saving: JSON in SharedPreferences.

## Stage 1 (done)
- New: game/world/maps/ (GameMap interface and registry, ClassicIndiaMap, JammuKashmirMap).
- ChunkStreamer takes a map; loads nearest chunks first with at most 4 queued (before: unlimited, grid order).
- GameSimulation asks the active map for heights, collision, roads and spawn. Its inline collision
  check moved unchanged into ClassicIndiaMap.hitsStatic. Map changes run on the simulation thread.
- GameRenderer draws the original hand-built meshes, signals and aircraft only on the original map.
- Main menu selector; minimap and world map follow the selected map; choice is saved.
- WorldData.kt, OuterWorld.kt, Town.kt and vehicle handling are unchanged.
- Missions belong to the original map, so starting one switches back to it.
- J&K preview: 6 x 6 km, 200 m chunks, seven fast-travel points, connected roads, low rolling ground.

## Known limits
- The original core meshes stay in memory while J&K is active.
- Position is not saved per map yet. J&K has no coins, traffic, NPCs, fuel or garages yet.
- No frustum culling or LOD was added in this stage.

## Next stages
2. Terrain: height field with mountains, valleys, snow line and river beds; flatten along road profiles.
   Add frustum culling and two terrain LOD levels before raising detail.
3. Roads: road splines with elevation, hairpins, bridges, tunnels, guard rails, matching collision.
4. Buildings and vegetation: per-region sets, instanced by chunk, only assets with verified licenses.
5. Traffic, NPCs, fuel, garages, missions and per-map saved position.
6. Weather and lighting: rain, snow, fog per region, wet and snow grip.
7. Profiling on a real phone: frame time, memory, chunk load hitches.

## Stage 2A report: terrain
Added: JkTerrain.kt (height field, ridged mountains, rock terraces, snow line, three rivers, three lakes,
plunge pool and waterfall, boulders); chunk meshes with skirts and two detail levels; whole-map skyline
mesh; view and behind-ridge culling; rivers and lakes on the minimap and world map.

Behaviour: deep water, slopes above about 40 degrees and large boulders block movement.
Roads keep their Stage 1 layout and now follow the valley floor (steepest grade 8.8%).

Tested on a desktop JVM: road collision and mesh clipping, grades, water clear of roads, fast travel,
chunk loading, triangle and draw-call budgets, map switching, missions, original-world drive result.
Offline previews rendered from the chunk meshes (not the game's renderer).
NOT tested: APK build, on-device rendering, frame rate, memory.

Not in 2A: trees, buildings, bridges, tunnels, hairpins, traffic.
