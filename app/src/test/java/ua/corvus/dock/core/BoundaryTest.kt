package ua.corvus.dock.core

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BoundaryTest {
    private val sourceRoot: File = sequenceOf(
        File("src/main/java"),
        File("app/src/main/java"),
    ).firstOrNull { it.isDirectory } ?: error("Не знайдено каталог вихідників")

    private fun sourceFiles(): List<File> {
        return sourceRoot.walkTopDown()
            .filter { it.isFile && (it.extension == "kt" || it.extension == "java") }
            .toList()
    }

    private fun relativePath(file: File): String {
        return file.relativeTo(sourceRoot).invariantSeparatorsPath
    }

    @Test
    fun coreDoesNotImportFeaturePackage() {
        val featureImport = Regex("""^\s*import\s+ua\.corvus\.dock\.feature\.""", RegexOption.MULTILINE)
        val offenders = sourceFiles().filter { file ->
            val path = relativePath(file)
            val isFeature = path.contains("ua/corvus/dock/feature/")
            val isCompositionRoot = path == "ua/corvus/dock/Features.kt"
            !isFeature && !isCompositionRoot && featureImport.containsMatchIn(file.readText())
        }.map { relativePath(it) }
        assertTrue("Ядро не може імпортувати feature.*: $offenders", offenders.isEmpty())
    }

    @Test
    fun featureModuleDoesNotImportAnotherFeature() {
        val featureImport = Regex(
            """^\s*import\s+ua\.corvus\.dock\.feature\.([A-Za-z0-9_]+)(?:\.[A-Za-z0-9_.*]+)?\s*$""",
            RegexOption.MULTILINE,
        )
        val modulePath = Regex("""ua/corvus/dock/feature/([^/]+)/""")
        val offenders = ArrayList<String>()
        for (file in sourceFiles()) {
            val path = relativePath(file)
            val ownModule = modulePath.find(path)?.groupValues?.get(1)
            for (match in featureImport.findAll(file.readText())) {
                val importedModule = match.groupValues[1]
                if (ownModule == null) {
                    if (path != "ua/corvus/dock/Features.kt") {
                        offenders += "$path -> $importedModule"
                    }
                } else if (importedModule != ownModule) {
                    offenders += "$path -> $importedModule"
                }
            }
        }
        assertTrue("Модуль не може імпортувати інший модуль: $offenders", offenders.isEmpty())
    }

    @Test
    fun previewDockViewNeverCallsSetTouchableRegion() {
        val dockViewPath = "ua/corvus/dock/overlay/DockView.kt"
        val dockView = File(sourceRoot, dockViewPath)
        assertTrue("Немає DockView.kt", dockView.isFile)
        val dockViewText = dockView.readText()

        assertTrue(
            "У DockView мусить бути обов'язковий прапорець applyTouchableRegion",
            dockViewText.contains("val applyTouchableRegion: Boolean"),
        )
        assertFalse(
            "Прапорець applyTouchableRegion не повинен мати дефолт",
            Regex("""val applyTouchableRegion: Boolean\s*=""").containsMatchIn(dockViewText),
        )

        val guard = "if (!applyTouchableRegion) return"
        val occurrences = Regex("setTouchableRegion").findAll(dockViewText)
            .map { it.range.first }
            .toList()
        assertTrue("DockView має викликати setTouchableRegion", occurrences.isNotEmpty())
        for (index in occurrences) {
            val functionStart = dockViewText.lastIndexOf("fun ", index)
            assertTrue(functionStart >= 0)
            val snippet = dockViewText.substring(functionStart, index)
            assertTrue(
                "Кожен виклик setTouchableRegion має бути під прапорцем applyTouchableRegion",
                snippet.contains(guard),
            )
        }

        val otherCalls = sourceFiles()
            .filter { relativePath(it) != dockViewPath }
            .filter { it.readText().contains("setTouchableRegion") }
            .map { relativePath(it) }
        assertTrue("Прев'ю не може викликати setTouchableRegion: $otherCalls", otherCalls.isEmpty())

        val preview = File(sourceRoot, "ua/corvus/dock/settings/SettingsScreen.kt")
        assertTrue("Прев'ю має створювати DockView з applyTouchableRegion=false", preview.isFile)
        assertTrue(
            preview.readText().contains("applyTouchableRegion = false"),
        )
        val service = File(sourceRoot, "ua/corvus/dock/service/DockService.kt")
        assertTrue(
            service.isFile && service.readText().contains("applyTouchableRegion = true"),
        )
    }
}
