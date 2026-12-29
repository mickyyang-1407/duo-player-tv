package app.utuvo.duoplayer.data

import android.content.Context
import app.utuvo.duoplayer.core.PersistedAppState
import app.utuvo.duoplayer.core.PlaybackHistoryItem
import app.utuvo.duoplayer.core.PlayerSettings
import app.utuvo.duoplayer.core.ServerProfile
import app.utuvo.duoplayer.core.IptvSubscription
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Atomic JSON storage in app-private filesDir.
 * If the file becomes unreadable, preserves it as `.corrupt.<timestamp>` instead of overwriting it.
 */
class AppStorage(context: Context) {
    private val file = File(context.filesDir, "duo_player_state.json")
    private val tmpFile = File(context.filesDir, "duo_player_state.json.tmp")
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    @Synchronized
    fun load(): PersistedAppState {
        if (!file.exists()) return PersistedAppState()
        return runCatching {
            val raw = file.readText(Charsets.UTF_8)
            json.decodeFromString(PersistedAppState.serializer(), raw)
        }.getOrElse {
            val backup = File(file.parentFile, "duo_player_state.corrupt.${System.currentTimeMillis()}.json")
            runCatching { file.copyTo(backup, overwrite = true) }
            PersistedAppState()
        }
    }

    @Synchronized
    fun save(state: PersistedAppState) {
        runCatching {
            val encoded = json.encodeToString(PersistedAppState.serializer(), state)
            tmpFile.writeText(encoded, Charsets.UTF_8)
            if (file.exists() && !tmpFile.renameTo(file)) {
                tmpFile.copyTo(file, overwrite = true)
                tmpFile.delete()
            } else if (!file.exists()) {
                tmpFile.renameTo(file)
            }
        }
    }

    fun upsertServer(state: PersistedAppState, profile: ServerProfile): PersistedAppState {
        val list = state.servers.toMutableList()
        val idx = list.indexOfFirst { it.id == profile.id }
        if (idx >= 0) list[idx] = profile else list.add(0, profile)
        return state.copy(servers = list).also(::save)
    }

    fun deleteServer(state: PersistedAppState, serverId: String): PersistedAppState {
        return state.copy(servers = state.servers.filterNot { it.id == serverId }).also(::save)
    }

    fun recordHistory(state: PersistedAppState, item: PlaybackHistoryItem): PersistedAppState {
        val filtered = state.history.filterNot { it.uri == item.uri }
        val updated = (listOf(item) + filtered).take(40)
        return state.copy(history = updated).also(::save)
    }

    fun clearHistory(state: PersistedAppState): PersistedAppState {
        return state.copy(history = emptyList()).also(::save)
    }

    fun addRecentUrl(state: PersistedAppState, url: String): PersistedAppState {
        val clean = url.trim()
        if (clean.isEmpty()) return state
        val updated = (listOf(clean) + state.recentUrls.filterNot { it == clean }).take(15)
        return state.copy(recentUrls = updated).also(::save)
    }

    fun upsertIptv(state: PersistedAppState, sub: IptvSubscription): PersistedAppState {
        val list = state.iptvSubscriptions.toMutableList()
        val idx = list.indexOfFirst { it.id == sub.id }
        if (idx >= 0) list[idx] = sub else list.add(0, sub)
        return state.copy(iptvSubscriptions = list).also(::save)
    }

    fun deleteIptv(state: PersistedAppState, id: String): PersistedAppState {
        return state.copy(iptvSubscriptions = state.iptvSubscriptions.filterNot { it.id == id }).also(::save)
    }

    fun updateSettings(state: PersistedAppState, settings: PlayerSettings): PersistedAppState {
        return state.copy(settings = settings).also(::save)
    }
}
