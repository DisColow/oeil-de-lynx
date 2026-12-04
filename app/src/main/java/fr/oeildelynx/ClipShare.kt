package fr.oeildelynx

import android.app.Activity
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File

/**
 * Partage de clips vers les autres applications (Messages, WhatsApp, Drive, e-mail…) par la feuille de
 * partage d’Android. Les clips de la médiathèque sont partagés par leur URI ; les fichiers privés
 * (anciens clips, clips de caméra téléchargés) passent par le FileProvider de l’application.
 */
internal object ClipShare {
    fun uriFor(activity: Activity, file: File): Uri = FileProvider.getUriForFile(activity, "${activity.packageName}.fileprovider", file)

    fun share(activity: Activity, uris: List<Uri>) {
        if (uris.isEmpty()) return
        val intent = if (uris.size == 1) Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris[0])
            else Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
        intent.type = "video/mp4"
        // ClipData : la permission de lecture est transmise à l’application choisie dans la feuille de partage.
        intent.clipData = ClipData.newRawUri("", uris[0]).apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        val title = if (uris.size == 1) "Partager le clip" else "Partager ${uris.size} clips"
        try {
            activity.startActivity(Intent.createChooser(intent, title))
        } catch (_: Exception) {
            Toast.makeText(activity, "Partage impossible : aucune application ne peut recevoir ces vidéos.", Toast.LENGTH_LONG).show()
        }
    }
}
