package com.example.platform

import android.graphics.Bitmap
import com.example.domain.model.AppLanguage
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

data class OcrTranslationResult(
    val detectedText: String,
    val detectedLanguageCode: String,
    val translatedText: String,
    val usedOfflineModel: Boolean
)

@Singleton
class MlKitTranslatorHelper @Inject constructor() {

    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private val languageIdentifier = LanguageIdentification.getClient()

    suspend fun recognizeAndTranslateBitmap(
        bitmap: Bitmap,
        targetLanguage: AppLanguage
    ): Result<OcrTranslationResult> {
        return try {
            val image = InputImage.fromBitmap(bitmap, 0)
            val visionText = recognizer.process(image).await()
            val raw = visionText.text.trim()
            if (raw.isBlank()) {
                return Result.failure(IllegalStateException("No readable sign or menu text detected in frame."))
            }
            translateRawText(raw, targetLanguage)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun translateRawText(
        rawText: String,
        targetLanguage: AppLanguage
    ): Result<OcrTranslationResult> {
        return try {
            val identifiedCode = runCatching {
                languageIdentifier.identifyLanguage(rawText).await()
            }.getOrDefault("und").let { if (it == "und") "en" else it }

            val sourceMlCode = TranslateLanguage.fromLanguageTag(identifiedCode) ?: TranslateLanguage.ENGLISH
            val targetMlCode = TranslateLanguage.fromLanguageTag(targetLanguage.code) ?: TranslateLanguage.TAMIL

            if (sourceMlCode == targetMlCode) {
                return Result.success(
                    OcrTranslationResult(
                        detectedText = rawText,
                        detectedLanguageCode = identifiedCode,
                        translatedText = rawText,
                        usedOfflineModel = true
                    )
                )
            }

            val options = TranslatorOptions.Builder()
                .setSourceLanguage(sourceMlCode)
                .setTargetLanguage(targetMlCode)
                .build()
            val translator = Translation.getClient(options)
            val conditions = DownloadConditions.Builder().build()

            val translated = runCatching {
                translator.downloadModelIfNeeded(conditions).await()
                translator.translate(rawText).await()
            }.getOrElse {
                translator.close()
                return Result.success(
                    OcrTranslationResult(
                        detectedText = rawText,
                        detectedLanguageCode = identifiedCode,
                        translatedText = "[Offline Dictionary Fallback -> ${targetLanguage.englishName}] $rawText",
                        usedOfflineModel = false
                    )
                )
            }
            translator.close()

            Result.success(
                OcrTranslationResult(
                    detectedText = rawText,
                    detectedLanguageCode = identifiedCode,
                    translatedText = translated,
                    usedOfflineModel = true
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
