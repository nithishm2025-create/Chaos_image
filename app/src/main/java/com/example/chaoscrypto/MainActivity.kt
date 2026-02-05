
package com.example.chaoscrypto

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import kotlin.math.floor

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    ChaosCryptoScreen()
                }
            }
        }
    }
}

@Composable
fun ChaosCryptoScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // State
    var originalBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var processedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var chaosKey by remember { mutableStateOf("0.45") }
    var isKeyInvalid by remember { mutableStateOf(false) }
    val chaosR = 3.99 // Control parameter (r)

    // Image Picker
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            val inputStream: InputStream? = context.contentResolver.openInputStream(it)
            originalBitmap = BitmapFactory.decodeStream(inputStream)
            processedBitmap = null // Reset on new image
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "Chaos Image Crypto",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Image Display Area
        val displayBitmap = processedBitmap ?: originalBitmap
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
                .background(Color.Gray.copy(alpha = 0.1f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (displayBitmap != null) {
                Image(
                    bitmap = displayBitmap.asImageBitmap(),
                    contentDescription = "Loaded Image",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )
            } else {
                Text("Select an Image", color = Color.Gray)
            }

            if (isLoading) {
                CircularProgressIndicator()
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Button(onClick = { launcher.launch("image/*") }) {
            Text("Load Image from Gallery")
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Inputs for Chaos Parameters
        OutlinedTextField(
            value = chaosKey,
            onValueChange = {
                chaosKey = it
                val key = it.toDoubleOrNull()
                isKeyInvalid = key == null || key < 0.0 || key > 1.0
            },
            label = { Text("Secret Key (0.0 - 1.0)") },
            modifier = Modifier.fillMaxWidth(),
            isError = isKeyInvalid,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )
        if (isKeyInvalid) {
            Text(
                text = "Please enter a valid number between 0.0 and 1.0",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(start = 16.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Action Buttons
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Button(
                    onClick = {
                        scope.launch {
                            isLoading = true
                            originalBitmap?.let { bmp ->
                                val key = chaosKey.toDouble()
                                val processed = withContext(Dispatchers.Default) {
                                    applyLogisticMapEncryption(bmp, key, chaosR)
                                }
                                processedBitmap = processed
                            }
                            isLoading = false
                        }
                    },
                    enabled = originalBitmap != null && processedBitmap == null && !isKeyInvalid && !isLoading
                ) {
                    Text("Encrypt")
                }
                Button(
                    onClick = {
                        scope.launch {
                            isLoading = true
                            // Re-apply the same logic to decrypt
                            originalBitmap?.let { bmp ->
                                val key = chaosKey.toDouble()
                                val processed = withContext(Dispatchers.Default) {
                                    applyLogisticMapEncryption(bmp, key, chaosR)
                                }
                                processedBitmap = processed
                            }
                            isLoading = false
                        }
                    },
                    enabled = originalBitmap != null && processedBitmap != null && !isKeyInvalid && !isLoading
                ) {
                    Text("Decrypt")
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Button(
                    onClick = { processedBitmap = null },
                    enabled = processedBitmap != null && !isLoading
                ) {
                    Text("Reset")
                }
                Button(
                    onClick = {
                        processedBitmap?.let {
                            val success = saveBitmap(context, it, "chaos_image_${System.currentTimeMillis()}")
                            val message = if (success) "Image saved to Gallery" else "Failed to save image"
                            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                        }
                    },
                    enabled = processedBitmap != null && !isLoading,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                ) {
                    Text("Save Image")
                }
            }
        }
    }
}

/**
 * THE CORE CHAOS LOGIC
 * Uses the Logistic Map: x_new = r * x_old * (1 - x_old)
 */
fun applyLogisticMapEncryption(source: Bitmap, x0: Double, r: Double): Bitmap {
    val width = source.width
    val height = source.height
    val pixels = IntArray(width * height)
    source.getPixels(pixels, 0, width, 0, 0, width, height)

    val chaosSequence = DoubleArray(pixels.size)
    var x = x0
    for (i in 0 until 100) { // Burn initial iterations
        x = r * x * (1 - x)
    }
    for (i in pixels.indices) {
        x = r * x * (1 - x)
        chaosSequence[i] = x
    }

    for (i in pixels.indices) {
        val pixel = pixels[i]
        val alpha = (pixel shr 24) and 0xFF
        val red = (pixel shr 16) and 0xFF
        val green = (pixel shr 8) and 0xFF
        val blue = pixel and 0xFF

        val chaosByte = floor(chaosSequence[i] * 10000).toInt() % 256

        val newRed = red xor chaosByte
        val newGreen = green xor chaosByte
        val newBlue = blue xor chaosByte

        pixels[i] = (alpha shl 24) or (newRed shl 16) or (newGreen shl 8) or newBlue
    }

    return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
}

/**
 * Saves a bitmap to the device's gallery.
 */
fun saveBitmap(context: Context, bitmap: Bitmap, displayName: String): Boolean {
    val contentValues = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, "$displayName.jpg")
        put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/ChaosCrypto")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
    }

    val resolver = context.contentResolver
    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)

    uri?.let {
        try {
            val outputStream: OutputStream? = resolver.openOutputStream(it)
            outputStream?.use { stream ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 100, stream)
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                contentValues.clear()
                contentValues.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, contentValues, null, null)
            }
            return true
        } catch (e: Exception) {
            e.printStackTrace()
            // Cleanup the pending entry
            resolver.delete(uri, null, null)
            return false
        }
    }
    return false
}
