package com.yourpackage.name

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.util.Base64
import android.util.JsonReader
import android.util.JsonToken
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStreamReader
import kotlin.math.sqrt

sealed class SnakeScreenState {
    object Loading : SnakeScreenState()
    data class Success(val bitmap: Bitmap) : SnakeScreenState()
    data class Error(val message: String) : SnakeScreenState()
}

data class ImagePart(val base64: String, val position: Int)

suspend fun assembleSnakeImageAsync(context: Context, fileName: String): Bitmap = withContext(Dispatchers.IO) {
    val rawParts = mutableListOf<ImagePart>()

    fun readPartsArray(reader: JsonReader) {
        reader.beginArray()
        while (reader.hasNext()) {
            if (reader.peek() == JsonToken.BEGIN_OBJECT) {
                var base64 = ""
                var position = -1
                reader.beginObject()
                while (reader.hasNext()) {
                    val name = reader.nextName()
                    val token = reader.peek()
                    if ((name == "base64" || name == "image") && token == JsonToken.STRING) {
                        base64 = reader.nextString()
                    } else if (name == "position" && token == JsonToken.NUMBER) {
                        position = reader.nextInt()
                    } else {
                        reader.skipValue()
                    }
                }
                reader.endObject()
                if (base64.isNotEmpty() && position != -1) {
                    rawParts.add(ImagePart(base64, position))
                }
            } else {
                reader.skipValue()
            }
        }
        reader.endArray()
    }
    context.assets.open(fileName).use { inputStream ->
        JsonReader(InputStreamReader(inputStream, "UTF-8")).use { reader ->
            val rootToken = reader.peek()
            if (rootToken == JsonToken.BEGIN_ARRAY) {
                readPartsArray(reader)
            } else if (rootToken == JsonToken.BEGIN_OBJECT) {
                reader.beginObject()
                while (reader.hasNext()) {
                    reader.nextName()
                    if (reader.peek() == JsonToken.BEGIN_ARRAY) {
                        readPartsArray(reader)
                        if (rawParts.isNotEmpty()) break
                    } else {
                        reader.skipValue()
                    }
                }
                reader.endObject()
            }
        }
    }

    if (rawParts.isEmpty()) {
        throw IllegalArgumentException("Data empty")
    }

    val parts = rawParts.distinctBy { it.position }.sortedBy { it.position }
    val totalElements = parts.size
    val n = sqrt(totalElements.toDouble()).toInt()

    if (n * n != totalElements) {
        throw IllegalArgumentException("Not a square matrix")
    }
    val firstChunkStr = if (parts[0].base64.contains(",")) parts[0].base64.substringAfter(",") else parts[0].base64
    val firstChunkBytes = Base64.decode(firstChunkStr, Base64.DEFAULT)
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(firstChunkBytes, 0, firstChunkBytes.size, options)

    val chunkWidth = options.outWidth
    val chunkHeight = options.outHeight
    val resultBitmap = Bitmap.createBitmap(
        n * chunkWidth,
        n * chunkHeight,
        Bitmap.Config.ARGB_8888
    )
    val canvas = Canvas(resultBitmap)
    val zigZagMap = Array(totalElements) { Pair(0, 0) }
    var r = 0
    var c = 0
    var goingUp = true

    for (i in 0 until totalElements) {
        zigZagMap[i] = Pair(r, c)
        if (goingUp) {
            if (c == n - 1) {
                r++
                goingUp = false
            } else if (r == 0) {
                c++
                goingUp = false
            } else {
                r--
                c++
            }
        } else {
            if (r == n - 1) {
                c++
                goingUp = true
            } else if (c == 0) {
                r++
                goingUp = true
            } else {
                r++
                c--
            }
        }
    }

    for (i in parts.indices) {
        val part = parts[i]

        val (row, col) = zigZagMap[i]

        val x = (col * chunkWidth).toFloat()
        val y = (row * chunkHeight).toFloat()

        val cleanStr = if (part.base64.contains(",")) part.base64.substringAfter(",") else part.base64
        val decodedBytes = Base64.decode(cleanStr, Base64.DEFAULT)
        val chunkBitmap = BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.size)

        if (chunkBitmap != null) {
            canvas.drawBitmap(chunkBitmap, x, y, null)
            chunkBitmap.recycle()
        }
    }

    rawParts.clear()
    resultBitmap
}

@Composable
fun SnakeImageScreen(fileName: String) {
    val context = LocalContext.current
    var screenState by remember { mutableStateOf<SnakeScreenState>(SnakeScreenState.Loading) }

    LaunchedEffect(fileName) {
        screenState = SnakeScreenState.Loading
        try {
            val finalBitmap = assembleSnakeImageAsync(context, fileName)
            screenState = SnakeScreenState.Success(finalBitmap)
        } catch (e: Exception) {
            screenState = SnakeScreenState.Error(e.localizedMessage ?: "Error")
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        when (val state = screenState) {
            is SnakeScreenState.Loading -> {
                CircularProgressIndicator(color = Color.White)
            }
            is SnakeScreenState.Success -> {
                Image(
                    bitmap = state.bitmap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            is SnakeScreenState.Error -> {
                Text(
                    text = state.message,
                    color = Color.Red,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
    }
}