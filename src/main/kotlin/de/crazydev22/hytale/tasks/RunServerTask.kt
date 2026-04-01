/*
 * Copyright 2026 Julian Krings
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package de.crazydev22.hytale.tasks

import de.crazydev22.hytale.HytaleDownloader
import de.crazydev22.hytale.extension.HytaleConfiguration
import org.apache.tools.ant.taskdefs.condition.Os
import org.gradle.api.GradleException
import org.gradle.api.artifacts.Configuration
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.JavaExec
import org.gradle.internal.impldep.com.sun.jna.platform.win32.Advapi32Util
import org.gradle.internal.impldep.com.sun.jna.platform.win32.WinReg
import java.io.File
import javax.inject.Inject
import kotlin.io.resolve

abstract class RunServerTask @Inject constructor(
    private val configuration: Configuration,
    ext: HytaleConfiguration
): JavaExec() {
    private val patchline = ext.patchline
    private val ext = ext.server

    private val useDownloader = ext.server.useDownloader
    private val downloader = HytaleDownloader(ext.server.downloaderDirectory, patchline, this)

    @get:InputFile
    abstract val jarFile: RegularFileProperty

    init {
        group = "hytale"
        description = "Runs the server"
    }

    override fun exec() {
        val files = resolve()

        standardInput = System.`in`
        workingDir = ext.runDirectory.get().asFile
        mainClass.set("com.hypixel.hytale.Main")
        classpath(configuration, jarFile)
        jvmArgs("-XX:AOTCache="+files.aotCache.absolutePath)

        val args = mutableListOf(
            "--assets", files.assets.absolutePath
        )

        if (ext.includeLocalMods.get() && installationDirectory?.exists() == true) {
            args += "--mods=${installationDirectory!!.resolve("UserData/Mods").absolutePath}"
        }

        if (ext.allowOp.get()) {
            args += "--allow-op"
        }

        if (ext.disableSentry.get()) {
            args += "--disable-sentry"
        }

        if (ext.sessionToken.isPresent) {
            args += "--session-token"
            args += ext.sessionToken.get()
        }

        if (ext.identityToken.isPresent) {
            args += "--identity-token"
            args += ext.identityToken.get()
        }

        if (ext.bootCommands.isPresent) {
            for (command in ext.bootCommands.get()) {
                args += "--boot-command"
                args += command
            }
        }

        args(args)

        println(this.args)
        super.exec()
    }

    private fun resolve(): ServerFiles {
        val local = installationDirectory?.resolve("install/${patchline.get()}/package/game/latest")
        if (local != null) {
            val assetsFile = local.resolve("Assets.zip")
            val serverFile = local.resolve("Server/HytaleServer.jar")
            val aotCacheFile = local.resolve("Server/HytaleServer.aot")

            if (assetsFile.exists() && serverFile.exists() && aotCacheFile.exists()) {
                return ServerFiles(assetsFile, serverFile, aotCacheFile)
            }
        }

        useDownloader.finalizeValue()
        if (!useDownloader.get()) {
            throw GradleException("No local installation found and downloader is disabled")
        }

        val downloaded = downloader.directory
        val assetsFile = downloaded.resolve("Assets.zip")
        val serverFile = downloaded.resolve("Server/HytaleServer.jar")
        val aotCacheFile = downloaded.resolve("Server/HytaleServer.aot")

        if (assetsFile.exists() && serverFile.exists() && aotCacheFile.exists()) {
            return ServerFiles(assetsFile, serverFile, aotCacheFile)
        }

        throw GradleException("Failed to download server files")
    }

    private val installationDirectory by lazy {
        when {
            Os.isFamily(Os.FAMILY_WINDOWS) -> File(Advapi32Util.registryGetStringValue(
                WinReg.HKEY_LOCAL_MACHINE, "SOFTWARE\\Hypixel Studios\\Hytale", "GameInstallPath"
            ))
            Os.isFamily(Os.FAMILY_MAC) -> File("${System.getProperty("user.home")}/Library/Application Support/Hytale")
            Os.isFamily(Os.FAMILY_UNIX) -> File("${System.getProperty("user.home")}/.var/app/com.hypixel.HytaleLauncher/data/Hytale")
            else -> {
                logger.warn("This operating system is not supported for detecting local server files.")
                null
            }
        }
    }

    private data class ServerFiles(
        val assets: File,
        val server: File,
        val aotCache: File
    )
}
