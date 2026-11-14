package com.hesham.pos.core.designsystem.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.hesham.pos.core.designsystem.theme.FieldBorder
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Tap-to-pick image used on item/category new-edit forms; copies the picked image into app storage. */
@Composable
fun ImagePicker(
    imagePath: String?,
    onImagePicked: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val path = withContext(Dispatchers.IO) { copyToAppStorage(context, uri) }
                onImagePicked(path)
            }
        }
    }

    Box(
        modifier = modifier
            .size(169.dp)
            .border(1.dp, FieldBorder, RoundedCornerShape(8.dp))
            .background(Color(0xFFF5F5F5), RoundedCornerShape(8.dp))
            .clickable {
                launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
        contentAlignment = Alignment.Center,
    ) {
        if (imagePath != null) {
            AsyncImage(model = File(imagePath), contentDescription = null, modifier = Modifier.size(169.dp))
        } else {
            Icon(Icons.Filled.Add, contentDescription = null, tint = Color(0xFFB3B3B3))
        }
    }
}

private fun copyToAppStorage(context: android.content.Context, uri: Uri): String {
    val imagesDir = File(context.filesDir, "images").apply { mkdirs() }
    val destination = File(imagesDir, "${UUID.randomUUID()}.jpg")
    context.contentResolver.openInputStream(uri)?.use { input ->
        destination.outputStream().use { output -> input.copyTo(output) }
    }
    return destination.absolutePath
}
