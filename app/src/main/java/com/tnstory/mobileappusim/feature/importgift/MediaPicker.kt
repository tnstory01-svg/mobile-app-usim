package com.tnstory.mobileappusim.feature.importgift

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * Selects a QR image using Photo Picker on supported devices, falling back to
 * [ActivityResultContracts.OpenDocument] on API 29 / non-GMS devices.
 * Never requests storage permissions or persistable URI grants.
 */
class MediaPickerController(
    private val launchPicker: () -> Unit,
) {
    fun open() = launchPicker()
}

@Composable
fun rememberQrImagePicker(
    onImageSelected: (Uri) -> Unit,
    onCancelled: () -> Unit,
): MediaPickerController {
    val context = LocalContext.current
    val usePhotoPicker = remember(context) {
        ActivityResultContracts.PickVisualMedia.isPhotoPickerAvailable(context)
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            onImageSelected(uri)
        } else {
            onCancelled()
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            onImageSelected(uri)
        } else {
            onCancelled()
        }
    }

    return remember(usePhotoPicker, photoPickerLauncher, openDocumentLauncher) {
        MediaPickerController {
            if (usePhotoPicker) {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
            } else {
                openDocumentLauncher.launch(arrayOf("image/*"))
            }
        }
    }
}
