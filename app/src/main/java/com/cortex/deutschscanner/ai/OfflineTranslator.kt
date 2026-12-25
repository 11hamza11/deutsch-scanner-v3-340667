package com.cortex.deutschscanner.ai

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

object OfflineTranslator {

    suspend fun isPackDownloaded(): Boolean {
        return try {
            val mgr = RemoteModelManager.getInstance()
            val deModel = TranslateRemoteModel.Builder(TranslateLanguage.GERMAN).build()
            val arModel = TranslateRemoteModel.Builder(TranslateLanguage.ARABIC).build()
            val hasDe = checkModel(mgr, deModel)
            val hasAr = checkModel(mgr, arModel)
            hasDe && hasAr
        } catch (_: Exception) {
            false
        }
    }

    suspend fun downloadPack(): Boolean {
        return try {
            val conditions = DownloadConditions.Builder().build()
            val opts = TranslatorOptions.Builder()
                .setSourceLanguage(TranslateLanguage.GERMAN)
                .setTargetLanguage(TranslateLanguage.ARABIC)
                .build()
            val client = Translation.getClient(opts)
            val ok = suspendCancellableCoroutine<Boolean> { cont ->
                client.downloadModelIfNeeded(conditions)
                    .addOnSuccessListener { if (cont.isActive) cont.resume(true) }
                    .addOnFailureListener { if (cont.isActive) cont.resume(false) }
            }
            client.close()
            ok
        } catch (_: Exception) {
            false
        }
    }

    suspend fun translateOffline(text: String, toGerman: Boolean): String? {
        return try {
            val src = if (toGerman) TranslateLanguage.ARABIC else TranslateLanguage.GERMAN
            val dst = if (toGerman) TranslateLanguage.GERMAN else TranslateLanguage.ARABIC
            val opts = TranslatorOptions.Builder()
                .setSourceLanguage(src)
                .setTargetLanguage(dst)
                .build()
            val client = Translation.getClient(opts)
            val result = suspendCancellableCoroutine<String?> { cont ->
                client.translate(text)
                    .addOnSuccessListener { out -> if (cont.isActive) cont.resume(out) }
                    .addOnFailureListener { if (cont.isActive) cont.resume(null) }
            }
            client.close()
            result?.trim()?.ifEmpty { null }
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun checkModel(mgr: RemoteModelManager, model: TranslateRemoteModel): Boolean =
        suspendCancellableCoroutine { cont ->
            mgr.isModelDownloaded(model)
                .addOnSuccessListener { downloaded -> if (cont.isActive) cont.resume(downloaded) }
                .addOnFailureListener { if (cont.isActive) cont.resume(false) }
        }
}
