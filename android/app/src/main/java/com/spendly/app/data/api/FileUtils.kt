package com.spendly.app.data.api

import android.content.Context
import android.net.Uri
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import java.io.FileOutputStream

fun uriToMultipartBody(context: Context, uri: Uri, paramName: String = "file"): MultipartBody.Part? {
    val contentResolver = context.contentResolver
    val myFile = File(context.cacheDir, "temp_ticket_${System.currentTimeMillis()}.jpg")

    try {
        val inputStream = contentResolver.openInputStream(uri) ?: return null
        val outputStream = FileOutputStream(myFile)
        inputStream.copyTo(outputStream)
        inputStream.close()
        outputStream.close()
    } catch (e: Exception) {
        e.printStackTrace()
        return null
    }

    val requestBody = myFile.asRequestBody("image/*".toMediaTypeOrNull())
    return MultipartBody.Part.createFormData(paramName, myFile.name, requestBody)
}