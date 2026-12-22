package com.looker.droidify.sync.common

import com.looker.droidify.data.model.Repo
import com.looker.droidify.network.Downloader
import com.looker.droidify.network.ProgressListener
import com.looker.droidify.network.header.authentication
import com.looker.droidify.network.header.ifModifiedSince
import com.looker.droidify.sync.v1.Diff
import com.looker.droidify.sync.v1.IndexType
import com.looker.droidify.utility.concat
import java.io.File

suspend fun Downloader.download(
    target: File,
    repo: Repo,
    indexType: IndexType,
    onProgress: ProgressListener? = null,
) = downloadToFile(
    url = concat(repo.address.removeSuffix("/"), "/", indexType.fileName.removePrefix("/")),
    target = target,
    block = onProgress,
    headers = {
        authentication(repo.authentication)
        if (indexType !is Diff) ifModifiedSince(repo.versionInfo)
    },
)
