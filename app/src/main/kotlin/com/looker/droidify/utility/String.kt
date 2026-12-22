@file:Suppress("NOTHING_TO_INLINE")

package com.looker.droidify.utility

inline fun concat(vararg parts: String): String {
    val builder = StringBuilder()
    parts.forEach(builder::append)
    return builder.toString()
}
