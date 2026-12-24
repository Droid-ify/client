package com.looker.droidify.service

import android.content.Context
import androidx.annotation.StringRes
import com.looker.droidify.data.encryption.sha256
import com.looker.droidify.data.model.hex
import com.looker.droidify.utility.common.extension.calculateHash
import com.looker.droidify.utility.common.extension.getPackageArchiveInfoCompat
import com.looker.droidify.utility.common.extension.signerHistory
import com.looker.droidify.utility.common.extension.singleSignature
import com.looker.droidify.utility.common.extension.versionCodeCompat
import java.io.File
import com.looker.droidify.R.string as strings

fun Context.validatePackage(
    file: File,
    hash: String,
    signature: String,
    packageName: String,
    versionCode: Long,
    permissions: List<String>,
): ValidationResult {
    val checksum = sha256(file).hex()
    if (!checksum.equals(hash, ignoreCase = true)) {
        return ValidationResult.Invalid.Hash
    }
    val packageInfo = packageManager.getPackageArchiveInfoCompat(file.path)
        ?: return ValidationResult.Invalid.FileFormat

    if (packageInfo.packageName != packageName) return ValidationResult.Invalid.PackageName
    if (packageInfo.versionCodeCompat != versionCode) return ValidationResult.Invalid.VersionCode

    if (packageInfo.singleSignature == null) return ValidationResult.Invalid.Signature
    val signerHashes = packageInfo.signerHistory.map { it.calculateHash() }
    if (signature.isNotBlank() && signerHashes.none { it.equals(signature, ignoreCase = true) })
        return ValidationResult.Invalid.Signature

    val pPermissions = packageInfo.permissions
        ?.map { it.name }
        ?.toSet()
        .orEmpty()

    if (!permissions.containsAll(pPermissions)) return ValidationResult.Invalid.Permissions

    return ValidationResult.Valid
}

sealed interface ValidationResult {
    data object Valid : ValidationResult

    sealed class Invalid(@StringRes val message: Int): ValidationResult {
        data object Permissions: Invalid(strings.invalid_permissions_error_DESC)
        data object Signature: Invalid(strings.invalid_signature_error_DESC)
        data object FileFormat: Invalid(strings.file_format_error_DESC)
        data object Hash: Invalid(strings.integrity_check_error_DESC)

        // TODO: Update String
        data object PackageName: Invalid(strings.invalid_metadata_error_DESC)
        data object VersionCode: Invalid(strings.invalid_metadata_error_DESC)
    }
}
