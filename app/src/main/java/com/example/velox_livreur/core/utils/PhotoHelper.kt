package com.example.velox_livreur.core.utils

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

object PhotoHelper {

    fun createTempPhotoFile(context: Context, prefix: String = "photo"): File {
        val dir = File(context.cacheDir, "photos").also { it.mkdirs() }
        return File.createTempFile("${prefix}_", ".jpg", dir)
    }

    fun getUri(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}
