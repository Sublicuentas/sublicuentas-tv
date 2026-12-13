package com.sublicuentas.tv.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/** Todo lo que la app guarda en el equipo (cuentas, perfiles, favoritos, progreso). */
class Store(context: Context) {
    private val sp: SharedPreferences = context.getSharedPreferences("sublicuentas_tv", Context.MODE_PRIVATE)

    // ------------------------------------------------------------------ cuentas
    fun accounts(): List<Account> = runCatching {
        val arr = JSONArray(sp.getString("accounts", "[]"))
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Account(o.optString("id"), o.optString("name"), o.optString("user"), o.optString("pass"), o.optString("server"))
        }
    }.getOrDefault(emptyList())

    fun saveAccounts(list: List<Account>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().put("id", it.id).put("name", it.name).put("user", it.username).put("pass", it.password).put("server", it.server))
        }
        sp.edit().putString("accounts", arr.toString()).apply()
    }

    var activeAccountId: String
        get() = sp.getString("active_account", "") ?: ""
        set(v) = sp.edit().putString("active_account", v).apply()

    fun workingDns(accountId: String): String = sp.getString("dns_ok_$accountId", "") ?: ""
    fun setWorkingDns(accountId: String, dns: String) = sp.edit().putString("dns_ok_$accountId", dns).apply()

    fun cachedDnsList(): List<String> = runCatching {
        val arr = JSONArray(sp.getString("dns_list", "[]"))
        (0 until arr.length()).map { arr.getString(it) }
    }.getOrDefault(emptyList())

    fun saveDnsList(list: List<String>) = sp.edit().putString("dns_list", JSONArray(list).toString()).apply()

    // ------------------------------------------------------------------ perfiles
    fun profiles(): List<Profile> = runCatching {
        val arr = JSONArray(sp.getString("profiles", "[]"))
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Profile(o.optString("id"), o.optString("name"), o.optString("avatar", "😊"),
                o.optLong("color", 0xFFD90A14), o.optBoolean("kids"), o.optString("pin"))
        }
    }.getOrDefault(emptyList())

    fun saveProfiles(list: List<Profile>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().put("id", it.id).put("name", it.name).put("avatar", it.avatar)
                .put("color", it.color).put("kids", it.kids).put("pin", it.pin))
        }
        sp.edit().putString("profiles", arr.toString()).apply()
    }

    var maxProfiles: Int
        get() = sp.getInt("max_profiles", 5).coerceIn(1, 8)
        set(v) = sp.edit().putInt("max_profiles", v.coerceIn(1, 8)).apply()

    // ------------------------------------------------------------------ favoritos / Mi Lista
    fun favorites(profileId: String): Set<String> =
        sp.getStringSet("fav_$profileId", emptySet())?.toSet() ?: emptySet()

    fun toggleFavorite(profileId: String, key: String): Boolean {
        val s = favorites(profileId).toMutableSet()
        val now = if (s.contains(key)) { s.remove(key); false } else { s.add(key); true }
        sp.edit().putStringSet("fav_$profileId", s).apply()
        return now
    }

    // ------------------------------------------------------------------ progreso (Seguir viendo)
    fun progress(profileId: String): Map<String, Progress> = runCatching {
        val o = JSONObject(sp.getString("prog_$profileId", "{}"))
        o.keys().asSequence().associateWith { k ->
            val p = o.getJSONObject(k)
            Progress(p.optLong("p"), p.optLong("d"), p.optLong("t"), p.optString("n"), p.optString("i"))
        }
    }.getOrDefault(emptyMap())

    fun saveProgress(profileId: String, key: String, posMs: Long, durMs: Long, title: String, image: String) {
        val o = runCatching { JSONObject(sp.getString("prog_$profileId", "{}")) }.getOrDefault(JSONObject())
        val terminado = durMs > 0 && posMs > durMs * 0.95
        if (terminado || posMs < 15_000) o.remove(key)
        else o.put(key, JSONObject().put("p", posMs).put("d", durMs).put("t", System.currentTimeMillis()).put("n", title).put("i", image))
        // máximo 60 entradas: se borran las más viejas
        if (o.length() > 60) {
            val viejas = o.keys().asSequence().map { it to o.getJSONObject(it).optLong("t") }.sortedBy { it.second }.take(o.length() - 60)
            viejas.forEach { o.remove(it.first) }
        }
        sp.edit().putString("prog_$profileId", o.toString()).apply()
    }

    fun recentChannels(profileId: String): List<Int> =
        (sp.getString("recent_live_$profileId", "") ?: "").split(",").mapNotNull { it.toIntOrNull() }

    fun pushRecentChannel(profileId: String, id: Int) {
        val l = (listOf(id) + recentChannels(profileId).filter { it != id }).take(20)
        sp.edit().putString("recent_live_$profileId", l.joinToString(",")).apply()
    }

    // ------------------------------------------------------------------ ajustes
    var adultPin: String
        get() = sp.getString("adult_pin", "") ?: ""
        set(v) = sp.edit().putString("adult_pin", v).apply()

    var lastProfileId: String
        get() = sp.getString("last_profile", "") ?: ""
        set(v) = sp.edit().putString("last_profile", v).apply()
}
