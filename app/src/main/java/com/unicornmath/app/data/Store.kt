package com.unicornmath.app.data

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import com.unicornmath.app.game.GameState
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream

/** Everything is saved locally on the phone in one JSON file (DataStore). */
object Store {
    val json = Json { ignoreUnknownKeys = true; encodeDefaults = false; allowStructuredMapKeys = true }

    private object GameSerializer : Serializer<GameState> {
        override val defaultValue = GameState()
        override suspend fun readFrom(input: InputStream): GameState = try {
            json.decodeFromString(GameState.serializer(), input.readBytes().decodeToString())
        } catch (e: Exception) {
            throw CorruptionException("Cannot read game state", e)
        }

        override suspend fun writeTo(t: GameState, output: OutputStream) {
            output.write(json.encodeToString(GameState.serializer(), t).encodeToByteArray())
        }
    }

    @Volatile private var instance: DataStore<GameState>? = null

    fun get(context: Context): DataStore<GameState> = instance ?: synchronized(this) {
        instance ?: DataStoreFactory.create(
            serializer = GameSerializer,
            corruptionHandler = androidx.datastore.core.handlers.ReplaceFileCorruptionHandler { GameState() },
            produceFile = { context.applicationContext.filesDir.resolve("unicorn_game.json") },
        ).also { instance = it }
    }
}
