package com.drinktea2win.chessscope.engine

import android.content.Context
import android.os.Build
import java.io.File
import java.io.IOException

/**
 * Installs a bundled Stockfish executable from app assets.
 *
 * Expected asset layout:
 * assets/stockfish/<Android ABI>/stockfish
 *
 * No engine binary is included in the repository yet. The installer reports
 * a clear error until a compatible, properly licensed binary is packaged.
 */
class StockfishInstaller(private val context: Context) {

    fun install(): File {
        val abi = Build.SUPPORTED_ABIS.firstOrNull { it in SUPPORTED_ABIS }
            ?: throw IOException("This device ABI is not supported by the bundled Stockfish build")

        val targetDirectory = File(context.filesDir, "engine").apply {
            if (!exists() && !mkdirs()) throw IOException("Cannot create engine directory")
        }
        val target = File(targetDirectory, "stockfish")

        val assetPath = "stockfish/$abi/stockfish"
        try {
            context.assets.open(assetPath).use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
        } catch (error: IOException) {
            throw IOException("Stockfish binary is missing for $abi. Add it under app/src/main/assets/$assetPath", error)
        }

        if (!target.setExecutable(true, true) && !target.canExecute()) {
            throw IOException("Cannot mark Stockfish executable")
        }
        return target
    }

    companion object {
        private val SUPPORTED_ABIS = setOf("arm64-v8a", "armeabi-v7a", "x86_64")
    }
}
