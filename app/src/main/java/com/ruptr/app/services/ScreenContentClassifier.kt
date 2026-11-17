package com.ruptr.app.services

import android.content.Context
import android.util.Log
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import org.tensorflow.lite.DataType
import org.tensorflow.lite.Interpreter

/**
 * Runs the bundled Open NSFW image model on one 224 x 224 frame, entirely on the device.
 * Not thread-safe: Screen Guard calls it from a single worker thread.
 */
internal class ScreenContentClassifier private constructor(private val interpreter: Interpreter) {
    private val input: ByteBuffer = ByteBuffer.allocateDirect(ScreenFramePreprocessor.INPUT_BYTES)
        .order(ByteOrder.nativeOrder())
    private val output = Array(1) { FloatArray(2) }

    /** Probability, 0..1, that the frame is explicit. */
    fun explicitScore(argbPixels: IntArray): Float {
        ScreenFramePreprocessor.fill(argbPixels, input)
        interpreter.run(input, output)
        return output[0][EXPLICIT_INDEX].coerceIn(0f, 1f)
    }

    fun close() {
        runCatching { interpreter.close() }
    }

    companion object {
        /** Place the Open NSFW TFLite model at app/src/main/assets under this name. */
        const val MODEL_ASSET = "screen_guard.tflite"
        private const val EXPLICIT_INDEX = 1
        private const val TAG = "RuptrScreenModel"

        fun isModelBundled(context: Context): Boolean = runCatching {
            MODEL_ASSET in context.assets.list("").orEmpty()
        }.getOrDefault(false)

        /**
         * Returns null when the model is missing or is not the expected shape, so a wrong file
         * disables Screen Guard instead of producing meaningless scores.
         */
        fun create(context: Context): ScreenContentClassifier? {
            if (!isModelBundled(context)) return null
            return runCatching {
                val interpreter = Interpreter(loadModel(context), Interpreter.Options().setNumThreads(2))
                val inputTensor = interpreter.getInputTensor(0)
                val outputTensor = interpreter.getOutputTensor(0)
                val size = ScreenFramePreprocessor.INPUT_SIZE
                val shapesMatch = inputTensor.dataType() == DataType.FLOAT32 &&
                    inputTensor.shape().contentEquals(intArrayOf(1, size, size, 3)) &&
                    outputTensor.dataType() == DataType.FLOAT32 &&
                    outputTensor.shape().contentEquals(intArrayOf(1, 2))
                if (!shapesMatch) {
                    interpreter.close()
                    error("Unexpected model shape for $MODEL_ASSET")
                }
                ScreenContentClassifier(interpreter)
            }.onFailure { Log.e(TAG, "Screen Guard model could not be loaded", it) }.getOrNull()
        }

        private fun loadModel(context: Context): ByteBuffer = runCatching {
            context.assets.openFd(MODEL_ASSET).use { descriptor ->
                FileInputStream(descriptor.fileDescriptor).channel.use { channel ->
                    channel.map(FileChannel.MapMode.READ_ONLY, descriptor.startOffset, descriptor.declaredLength)
                }
            }
        }.getOrElse {
            // A compressed asset cannot be memory-mapped; read it once instead.
            val bytes = context.assets.open(MODEL_ASSET).use { it.readBytes() }
            ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).apply {
                put(bytes)
                rewind()
            }
        }
    }
}
