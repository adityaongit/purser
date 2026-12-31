package dev.adityaongit.expenses.ui.entry

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.X
import dev.adityaongit.expenses.data.Bills
import dev.adityaongit.expenses.ui.kit.sharedUri
import java.io.File
import kotlinx.coroutines.launch

/**
 * Opens the camera or the photo picker; [onPicked] gets the stored file name. No permissions needed
 * for either.
 */
class BillPicker(val camera: () -> Unit, val gallery: () -> Unit)

@Composable
fun rememberBillPicker(onPicked: (String) -> Unit): BillPicker {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shot = remember {
        File(context.cacheDir, "camera").apply { mkdirs() }.let { File(it, "shot.jpg") }
    }
    val shotUri = remember {
        context.sharedUri(shot)
    }
    val take =
        rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
            scope.launch {
                if (ok) Bills.import(context, shotUri)?.let(onPicked)
                shot.delete()
            }
        }
    val pick =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) scope.launch { Bills.import(context, uri)?.let(onPicked) }
        }
    return remember {
        BillPicker(
            camera = {
                // The last one, if the app was closed before it came back.
                shot.delete()
                take.launch(shotUri)
            },
            gallery = {
                pick.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
        )
    }
}

@Composable
private fun loadBill(name: String, maxSide: Int): ImageBitmap? {
    val context = LocalContext.current
    return produceState<ImageBitmap?>(null, name, maxSide) {
            value = Bills.load(context, name, maxSide)?.asImageBitmap()
        }
        .value
}

@Composable
fun BillThumb(name: String, size: Dp, onClick: () -> Unit) {
    val image = loadBill(name, 256)
    Box(
        Modifier.size(size)
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable(onClickLabel = "View bill photo", onClick = onClick)
    ) {
        if (image != null)
            Image(image, "Bill photo", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

/** The bill full screen on black. */
@Composable
fun BillViewer(name: String, onDismiss: () -> Unit) {
    val image = loadBill(name, 2048)
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            if (image != null)
                Image(image, "Bill photo", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(8.dp),
                colors = IconButtonDefaults.iconButtonColors(contentColor = Color.White),
            ) {
                Icon(PhosphorIcons.Bold.X, "Close")
            }
        }
    }
}
