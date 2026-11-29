package com.x1colegal.browserengine

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession.PromptDelegate.FilePrompt
import org.mozilla.geckoview.GeckoSession.PromptDelegate.PromptResponse

internal class BrowserFilePicker(private val context: Context, private val scope: CoroutineScope) {
    var launchPicker: ((Intent) -> Unit)? = null
    private var pending: Pair<FilePrompt, GeckoResult<PromptResponse>>? = null
    private val staging by lazy {
        File(context.cacheDir, "file-uploads").apply {
            mkdirs()
            val cutoff = System.currentTimeMillis() - 24L * 60 * 60 * 1000
            listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.deleteRecursively() }
        }
    }

    fun open(prompt: FilePrompt): GeckoResult<PromptResponse> {
        val launch = launchPicker
        if (pending != null || launch == null || prompt.type == FilePrompt.Type.FOLDER) {
            return GeckoResult.fromValue(prompt.dismiss())
        }
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            // HTML's accept attribute is a hint. Android filters by provider-reported MIME,
            // which can hide valid files when a site lists extensions or the provider uses a generic type.
            type = "*/*"
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, prompt.type == FilePrompt.Type.MULTIPLE)
        }
        val result = GeckoResult<PromptResponse>()
        pending = prompt to result
        try {
            launch(intent)
        } catch (_: android.content.ActivityNotFoundException) {
            pending = null
            result.complete(prompt.dismiss())
        }
        return result
    }

    fun deliver(resultCode: Int, data: Intent?) {
        val (prompt, result) = pending ?: return
        pending = null
        if (prompt.isComplete) return
        val uris = if (resultCode == Activity.RESULT_OK && data != null) {
            buildList {
                data.clipData?.let { clips ->
                    repeat(clips.itemCount) { clips.getItemAt(it).uri?.let(::add) }
                }
                data.data?.let(::add)
            }.distinct().filter { it.scheme == "content" }
        } else emptyList()
        val selected = if (prompt.type == FilePrompt.Type.MULTIPLE) uris else uris.take(1)
        scope.launch {
            val files = try {
                withContext(Dispatchers.IO) { selected.map(::stageFile).toTypedArray() }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                android.util.Log.w("BrowserEngine", "Unable to read selected upload: ${error.javaClass.simpleName}")
                emptyArray()
            }
            if (!prompt.isComplete) {
                result.complete(if (files.isEmpty()) prompt.dismiss() else prompt.confirm(context, files))
            }
        }
    }

    private fun stageFile(uri: Uri): Uri {
        val resolver = context.contentResolver
        val displayName = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
        val name = displayName?.substringAfterLast('/')?.substringAfterLast('\\')
            ?.takeIf { it.isNotBlank() && it != "." && it != ".." } ?: "upload"
        // GeckoView 143 needs a filesystem path even when the document provider grants URI access.
        val folder = File(staging, java.util.UUID.randomUUID().toString())
        if (!folder.mkdir()) throw IOException("Unable to create upload cache directory")
        val file = File(folder, name)
        try {
            val input = resolver.openInputStream(uri) ?: throw IOException("Selected document is unreadable")
            input.use { source -> file.outputStream().use { source.copyTo(it) } }
            return Uri.fromFile(file)
        } catch (error: Exception) {
            file.delete()
            folder.delete()
            throw error
        }
    }
}
