package io.github.warleysr.nsfwblocker.patches

import app.morphe.patcher.Patcher
import app.morphe.patcher.PatcherConfig
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import java.io.File
import java.util.zip.ZipFile
import kotlin.io.path.createTempDirectory
import kotlin.test.assertFalse

class Reddit2026_51_0_PatchTest {
    @Test
    fun testPatchReddit2026_51_0() {
        val apkm = File(
            """C:\Users\safe\Downloads\com.reddit.frontpage_2026.51.0-2651001_3arch_6dpi_23lang_66b701b022f196e604ab59f97aa38b6b_apkmirror.com.apkm"""
        )
        assumeTrue(apkm.exists(), "Reference APKM must exist to run integration patch test")

        val tempDir = createTempDirectory("nsfw-test-51").toFile()
        val baseApk = File(tempDir, "base.apk")
        ZipFile(apkm).use { zip ->
            val entry = zip.getEntry("base.apk")
            requireNotNull(entry) { "base.apk not found inside APKM" }
            zip.getInputStream(entry).use { input ->
                baseApk.outputStream().use { output -> input.copyTo(output) }
            }
        }

        val workspace = File(tempDir, "workspace")
        val warnings = mutableListOf<String>()
        val logger = java.util.logging.Logger.getLogger("io.github.warleysr.nsfwblocker.patches")
        val handler = object : java.util.logging.Handler() {
            override fun publish(record: java.util.logging.LogRecord) {
                if (record.level.intValue() >= java.util.logging.Level.WARNING.intValue()) {
                    warnings.add("${record.level}: ${record.message}")
                }
            }
            override fun flush() = Unit
            override fun close() = Unit
        }
        logger.addHandler(handler)
        try {
            Patcher(PatcherConfig(baseApk, workspace)).use { patcher ->
                patcher += setOf(blockNsfwContentPatch, removeDownloadOptionPatch)
                runBlocking {
                    patcher().collect { result ->
                        println("Patch result for ${result.patch.name}: exception=${result.exception}")
                        result.exception?.let { throw it }
                    }
                }
                // Compile patched DEX and resources to verify bytecode validity.
                patcher.get()
            }
        } finally {
            logger.removeHandler(handler)
        }

        assertFalse(warnings.isNotEmpty(), "Expected no patch warnings, got: $warnings")
    }
}
