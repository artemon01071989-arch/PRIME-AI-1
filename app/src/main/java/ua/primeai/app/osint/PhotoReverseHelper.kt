package ua.primeai.app.osint

import android.content.Context
import android.content.Intent
import android.net.Uri

/** Hands a user-selected image to an installed share target; never uploads silently. */
class PhotoReverseHelper {
    fun createShareIntent(context: Context, imageUri: Uri): Intent =
        Intent(Intent.ACTION_SEND).apply {
            type = context.contentResolver.getType(imageUri) ?: "image/*"
            putExtra(Intent.EXTRA_STREAM, imageUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            putExtra(Intent.EXTRA_TEXT, "Зображення для зворотного пошуку. Перевірте адресу сервісу перед надсиланням.")
        }
    fun tinEyePage(): Uri = Uri.parse("https://tineye.com/")
}
