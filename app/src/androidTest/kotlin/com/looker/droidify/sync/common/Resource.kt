package com.looker.droidify.sync.common

import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.io.InputStream

fun assets(name: String): InputStream {
    return InstrumentationRegistry.getInstrumentation().context.assets.open(name)
}

/** Copies the asset [name] to the cache directory of the app under test */
fun assetFile(name: String): File {
    val context = InstrumentationRegistry.getInstrumentation().targetContext
    val file = File(context.cacheDir, name)
    assets(name).use { input -> file.outputStream().use { input.copyTo(it) } }
    return file
}
