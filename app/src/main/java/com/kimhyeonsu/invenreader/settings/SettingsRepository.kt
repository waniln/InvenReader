package com.kimhyeonsu.invenreader.settings

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "inven_reader_settings")

data class FavoriteBoard(val url: String, val name: String)

data class PronunciationEntry(val pattern: String, val replacement: String)

/**
 * 설계서 10.4·v2-3 설정값(시작 페이지, 즐겨찾기, 발음 치환 사전)을 DataStore에 저장한다.
 * 목록은 Gson으로 JSON 직렬화해서 하나의 문자열 키에 넣는다 — 개인 앱 규모에 Room까지는 과함.
 */
class SettingsRepository(context: Context) {

    private val appContext = context.applicationContext
    private val gson = Gson()

    private object Keys {
        val START_URL = stringPreferencesKey("start_url")
        val FAVORITES = stringPreferencesKey("favorites")
        val PRONUNCIATION = stringPreferencesKey("pronunciation")
    }

    val startUrl: Flow<String> = appContext.settingsDataStore.data.map { prefs ->
        prefs[Keys.START_URL] ?: DEFAULT_START_URL
    }

    val favorites: Flow<List<FavoriteBoard>> = appContext.settingsDataStore.data.map { prefs ->
        decodeList(prefs[Keys.FAVORITES])
    }

    val pronunciationDictionary: Flow<List<PronunciationEntry>> = appContext.settingsDataStore.data.map { prefs ->
        decodeList(prefs[Keys.PRONUNCIATION])
    }

    suspend fun setStartUrl(url: String) {
        appContext.settingsDataStore.edit { it[Keys.START_URL] = url }
    }

    suspend fun addFavorite(favorite: FavoriteBoard) {
        appContext.settingsDataStore.edit { prefs ->
            val current = decodeList<FavoriteBoard>(prefs[Keys.FAVORITES])
            val updated = current.filterNot { it.url == favorite.url } + favorite
            prefs[Keys.FAVORITES] = gson.toJson(updated)
        }
    }

    suspend fun removeFavorite(url: String) {
        appContext.settingsDataStore.edit { prefs ->
            val current = decodeList<FavoriteBoard>(prefs[Keys.FAVORITES])
            prefs[Keys.FAVORITES] = gson.toJson(current.filterNot { it.url == url })
        }
    }

    suspend fun addPronunciationEntry(entry: PronunciationEntry) {
        appContext.settingsDataStore.edit { prefs ->
            val current = decodeList<PronunciationEntry>(prefs[Keys.PRONUNCIATION])
            val updated = current.filterNot { it.pattern == entry.pattern } + entry
            prefs[Keys.PRONUNCIATION] = gson.toJson(updated)
        }
    }

    suspend fun removePronunciationEntry(pattern: String) {
        appContext.settingsDataStore.edit { prefs ->
            val current = decodeList<PronunciationEntry>(prefs[Keys.PRONUNCIATION])
            prefs[Keys.PRONUNCIATION] = gson.toJson(current.filterNot { it.pattern == pattern })
        }
    }

    private inline fun <reified T> decodeList(json: String?): List<T> {
        if (json.isNullOrBlank()) return emptyList()
        val type = TypeToken.getParameterized(List::class.java, T::class.java).type
        return gson.fromJson(json, type)
    }

    companion object {
        const val DEFAULT_START_URL = "https://m.inven.co.kr/lostark"
    }
}
