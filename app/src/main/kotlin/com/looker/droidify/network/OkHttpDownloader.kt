package com.looker.droidify.network

import com.looker.droidify.network.header.inRange
import java.io.File
import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection.HTTP_NOT_MODIFIED
import java.net.SocketTimeoutException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.InternalCoroutinesApi
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Headers
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okio.BufferedSink
import okio.BufferedSource
import okio.appendingSink
import okio.buffer

internal class OkHttpDownloader(
    private val client: OkHttpClient,
    private val dispatcher: CoroutineDispatcher,
) : Downloader {

    override suspend fun headCall(
        url: String,
        headers: Headers.Builder.() -> Unit,
    ): NetworkResponse = withContext(dispatcher) {
        try {
            val request = request(url, headers).head().build()
            client.newCall(request).executeCancellable { it.asNetworkResponse() }
        } catch (e: IOException) {
            e.asNetworkError()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            NetworkResponse.Error.Unknown(e)
        }
    }

    override suspend fun downloadToFile(
        url: String,
        target: File,
        headers: Headers.Builder.() -> Unit,
        block: ProgressListener?,
    ): NetworkResponse = withContext(dispatcher) {
        try {
            val fileSize = target.length()
            val request = request(url) {
                if (fileSize > 0) inRange(fileSize)
                headers()
            }.build()
            client.newCall(request).executeCancellable { response ->
                val networkResponse = response.asNetworkResponse()
                if (networkResponse !is NetworkResponse.Success) {
                    return@executeCancellable networkResponse
                }

                target.appendingSink().buffer().use { sink ->
                    response.body.source().copyTo(
                        sink = sink,
                        alreadyRead = fileSize,
                        contentLength = response.body.contentLength().takeIf { it >= 0 },
                        block = block,
                    )
                }
                networkResponse
            }
        } catch (e: IOException) {
            e.asNetworkError()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            NetworkResponse.Error.Unknown(e)
        }
    }

    private suspend fun BufferedSource.copyTo(
        sink: BufferedSink,
        alreadyRead: Long,
        contentLength: Long?,
        block: ProgressListener?,
    ) = withContext(dispatcher) {
        var totalRead = 0L
        while (true) {
            val read = read(sink.buffer, DEFAULT_BUFFER_SIZE.toLong())
            if (read == -1L) break
            sink.emitCompleteSegments()
            totalRead += read
            block?.invoke(
                DataSize(totalRead + alreadyRead),
                contentLength?.let { DataSize(it + alreadyRead) },
            )
        }
    }
}

private fun request(
    url: String,
    headers: Headers.Builder.() -> Unit,
): Request.Builder = Request.Builder()
    .url(url)
    .headers(Headers.Builder().apply(headers).build())

@OptIn(InternalCoroutinesApi::class)
private suspend inline fun <T> Call.executeCancellable(block: (Response) -> T): T {
    val handle = currentCoroutineContext().job.invokeOnCompletion(onCancelling = true) { cancel() }
    try {
        return execute().use(block)
    } finally {
        handle.dispose()
    }
}

private fun IOException.asNetworkError(): NetworkResponse.Error = when (this) {
    is SocketTimeoutException -> NetworkResponse.Error.SocketTimeout(this)
    is ConnectException -> NetworkResponse.Error.ConnectionTimeout(this)
    else -> NetworkResponse.Error.IO(this)
}

private fun Response.asNetworkResponse(): NetworkResponse =
    if (isSuccessful || code == HTTP_NOT_MODIFIED) {
        NetworkResponse.Success(code, headers.getDate("Last-Modified"), header("ETag"))
    } else {
        NetworkResponse.Error.Http(code)
    }
