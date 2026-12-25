package com.looker.droidify.datastore.exporter

import android.content.Context
import android.net.Uri
import com.looker.droidify.datastore.Settings
import com.looker.droidify.utility.common.Exporter
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.encodeToStream
import kotlinx.serialization.json.okio.decodeFromBufferedSource
import okio.buffer
import okio.source
import java.io.IOException

@OptIn(ExperimentalSerializationApi::class)
class SettingsExporter(
    private val context: Context,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
    private val json: Json,
) : Exporter<Settings> {

    override suspend fun export(item: Settings, target: Uri) {
        scope.launch(ioDispatcher) {
            try {
                context.contentResolver.openOutputStream(target, "wt").use {
                    if (it != null) json.encodeToStream(item, it)
                }
            } catch (e: SerializationException) {
                e.printStackTrace()
                cancel()
            } catch (e: IOException) {
                e.printStackTrace()
                cancel()
            }
        }
    }

    override suspend fun import(target: Uri): Settings = withContext(ioDispatcher) {
        try {
            context.contentResolver.openInputStream(target).use {
                checkNotNull(it) { "Null input stream for import file" }
                json.decodeFromBufferedSource(it.source().buffer())
            }
        } catch (e: SerializationException) {
            e.printStackTrace()
            throw IllegalStateException(e.message)
        } catch (e: IOException) {
            e.printStackTrace()
            throw IllegalStateException(e.message)
        }
    }
}
