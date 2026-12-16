package dev.sample.modrinthplugin

import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.progress.Task
import com.intellij.openapi.ui.Messages
import dev.modrinthkt.ModrinthClient
import dev.remotezip.RemoteZip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

/**
 * Small integration example for the Modrinth SDK and RemoteZip helper libraries.
 *
 * Network requests run in a background task, never on the IntelliJ event-dispatch thread.
 */
class InspectLibrariesAction : AnAction() {

    override fun actionPerformed(event: AnActionEvent) {
        val project = event.project ?: return
        val archiveUrl = Messages.showInputDialog(
            project,
            "Enter an HTTP(S) URL to a ZIP archive that supports byte-range requests:",
            "Inspect Remote ZIP",
            Messages.getQuestionIcon(),
        )?.trim()?.takeIf(String::isNotEmpty) ?: return

        object : Task.Backgroundable(project, "Inspecting Modrinth and remote ZIP", true) {
            override fun run(indicator: ProgressIndicator) {
                val result = runCatching {
                    runBlocking(Dispatchers.IO) {
                        indicator.text = "Fetching Modrinth project metadata"
                        val modrinthTitle = ModrinthClient {
                            userAgent = "modrinth-intellij-plugin/1.0.0"
                        }.use { client ->
                            client.projects.get("fabric-api").title
                        }

                        indicator.text = "Reading remote ZIP directory"
                        val entries = RemoteZip.open(archiveUrl).use { archive ->
                            archive.entries
                                .take(10)
                                .joinToString(separator = "\\n") { entry ->
                                    "${entry.name} (${entry.size} bytes)"
                                }
                        }

                        "Modrinth project: $modrinthTitle\\n\\nFirst ZIP entries:\\n$entries"
                    }
                }.fold(
                    onSuccess = { it },
                    onFailure = { error ->
                        "Inspection failed: ${error.message ?: error::class.simpleName}"
                    },
                )

                ApplicationManager.getApplication().invokeLater {
                    if (!project.isDisposed) {
                        Messages.showInfoMessage(project, result, "Library Integration Sample")
                    }
                }
            }
        }.queue()
    }
}
