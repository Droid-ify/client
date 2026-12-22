package com.looker.droidify.sync.v1

sealed class IndexType(val fileName: String)

object V1 : IndexType("index-v1.jar")
object Entry : IndexType("entry.jar")
class Diff(path: String) : IndexType(path)
object V2 : IndexType("index-v2.json")
