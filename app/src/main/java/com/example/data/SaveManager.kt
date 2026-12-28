package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class SaveManager(context: Context) {
    private val prefs = context.getSharedPreferences("india_bike_life_3d_save", Context.MODE_PRIVATE)

    fun load(): SaveData {
        val raw = prefs.getString(KEY_SAVE, null) ?: return SaveData()
        return runCatching {
            val json = JSONObject(raw)
            val unlocked = mutableSetOf<String>()
            val unlockedArr = json.optJSONArray("unlocked") ?: JSONArray()
            for (i in 0 until unlockedArr.length()) {
                unlocked.add(unlockedArr.getString(i))
            }
            VehicleCatalog.ALL.filter { it.unlockedByDefault }.forEach { unlocked.add(it.id) }

            val colors = mutableMapOf<String, Int>()
            val colorsObj = json.optJSONObject("colors")
            if (colorsObj != null) {
                val keys = colorsObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    colors[k] = colorsObj.optInt(k)
                }
            }

            val completed = mutableSetOf<String>()
            val compArr = json.optJSONArray("completed") ?: JSONArray()
            for (i in 0 until compArr.length()) {
                completed.add(compArr.getString(i))
            }

            val sObj = json.optJSONObject("settings") ?: JSONObject()
            val settings = GameSettings(
                graphicsQuality = GraphicsQuality.entries.find {
                    it.name == sObj.optString("graphics", GraphicsQuality.MEDIUM.name)
                } ?: GraphicsQuality.MEDIUM,
                dayNightMode = DayNightMode.entries.find {
                    it.name == sObj.optString("dayNight", DayNightMode.DAY.name)
                } ?: DayNightMode.DAY,
                trafficDensity = sObj.optInt("trafficDensity", 14).coerceIn(0, 24),
                masterVolume = sObj.optDouble("masterVolume", 0.85).toFloat().coerceIn(0f, 1f),
                engineVolume = sObj.optDouble("engineVolume", 0.70).toFloat().coerceIn(0f, 1f),
                sfxVolume = sObj.optDouble("sfxVolume", 0.85).toFloat().coerceIn(0f, 1f),
                soundEnabled = sObj.optBoolean("soundEnabled", true),
                steeringMode = SteeringMode.entries.find {
                    it.name == sObj.optString("steeringMode", SteeringMode.BUTTONS.name)
                } ?: SteeringMode.BUTTONS,
                steeringSensitivity = sObj.optDouble("sensitivity", 1.0).toFloat().coerceIn(0.5f, 1.8f),
                controlOpacity = sObj.optDouble("controlOpacity", 0.88).toFloat().coerceIn(0.4f, 1.0f),
                vibrationEnabled = sObj.optBoolean("vibrationEnabled", true),
                controlScale = sObj.optDouble("controlScale", 1.0).toFloat().coerceIn(0.8f, 1.25f)
            )

            SaveData(
                coins = json.optInt("coins", 2500).coerceAtLeast(0),
                unlockedVehicleIds = unlocked,
                selectedVehicleId = json.optString("selectedVehicleId", "bike_sports"),
                vehicleColors = colors,
                completedMissionIds = completed,
                totalDistanceKm = json.optDouble("totalDistanceKm", 0.0).toFloat(),
                settings = settings,
                selectedMapId = json.optString("selectedMapId", "india_classic")
            )
        }.getOrDefault(SaveData())
    }

    fun save(data: SaveData) {
        val json = JSONObject().apply {
            put("coins", data.coins)
            put("selectedMapId", data.selectedMapId)
            put("selectedVehicleId", data.selectedVehicleId)
            put("totalDistanceKm", data.totalDistanceKm.toDouble())
            put("unlocked", JSONArray().apply {
                data.unlockedVehicleIds.forEach { put(it) }
            })
            put("colors", JSONObject().apply {
                data.vehicleColors.forEach { (k, v) -> put(k, v) }
            })
            put("completed", JSONArray().apply {
                data.completedMissionIds.forEach { put(it) }
            })
            put("settings", JSONObject().apply {
                put("graphics", data.settings.graphicsQuality.name)
                put("dayNight", data.settings.dayNightMode.name)
                put("trafficDensity", data.settings.trafficDensity)
                put("masterVolume", data.settings.masterVolume.toDouble())
                put("engineVolume", data.settings.engineVolume.toDouble())
                put("sfxVolume", data.settings.sfxVolume.toDouble())
                put("soundEnabled", data.settings.soundEnabled)
                put("steeringMode", data.settings.steeringMode.name)
                put("sensitivity", data.settings.steeringSensitivity.toDouble())
                put("controlOpacity", data.settings.controlOpacity.toDouble())
                put("vibrationEnabled", data.settings.vibrationEnabled)
                put("controlScale", data.settings.controlScale.toDouble())
            })
        }
        prefs.edit().putString(KEY_SAVE, json.toString()).apply()
    }

    companion object {
        private const val KEY_SAVE = "save_json_v1"
    }
}
