package com.angel.personalizacion.ai

import android.content.Context
import androidx.work.Data
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters

class AiWorker(context: Context, params: WorkerParameters) : Worker(context, params) {

    override fun doWork(): Result {
        val provider = AiProvider.valueOf(inputData.getString("provider") ?: return Result.failure())
        val prompt = inputData.getString("prompt").orEmpty()
        val store = AiStore(applicationContext, provider)

        val answer = if (store.apiKey.isBlank()) {
            "Agrega tu clave de API de ${provider.title} en la app Aura."
        } else {
            try {
                AiClient.ask(provider, store.apiKey, store.model, prompt).ifBlank { "(Sin respuesta)" }
            } catch (e: Exception) {
                "Error: ${e.message ?: e.javaClass.simpleName}"
            }
        }
        store.response = answer
        store.busy = false
        AiWidget.update(applicationContext, provider)
        return Result.success()
    }

    companion object {
        fun run(context: Context, provider: AiProvider, prompt: String) {
            val store = AiStore(context, provider)
            store.busy = true
            AiWidget.update(context, provider)
            val data = Data.Builder()
                .putString("provider", provider.name)
                .putString("prompt", prompt)
                .build()
            val request = OneTimeWorkRequest.Builder(AiWorker::class.java).setInputData(data).build()
            WorkManager.getInstance(context.applicationContext).enqueue(request)
        }
    }
}
