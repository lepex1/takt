package app.takt

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import java.util.concurrent.TimeUnit

internal class ProfileShareFileProvider : FileProvider()

/** Opens the system share sheet for a standalone copy of the active profile. */
internal fun shareActiveProfile(context: Context, repository: ScheduleRepository) {
    val json = repository.exportActiveProfileJson()
    val directory = File(context.cacheDir, "profile-shares")
    check(directory.mkdirs() || directory.isDirectory)

    // Keep recent exports available to recipients that open their URI after the chooser closes.
    val cutoff = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(1)
    directory.listFiles()?.forEach { if (it.isFile && it.lastModified() < cutoff) it.delete() }

    val file = File.createTempFile("takt-profile-", ".json", directory)
    try {
        file.writeText(json, Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.profile-share", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri("schedule.json", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, null))
    } catch (e: Exception) {
        runCatching { file.delete() }
        throw e
    }
}
