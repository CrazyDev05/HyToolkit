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
package de.crazydev22.hytale

import org.gradle.api.Task
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.internal.os.OperatingSystem
import java.io.File
import java.net.URI
import java.nio.channels.FileChannel
import java.nio.channels.FileLock
import java.nio.channels.OverlappingFileLockException
import java.nio.file.StandardOpenOption
import java.util.concurrent.ForkJoinPool
import java.util.concurrent.Semaphore
import java.util.zip.ZipFile

class HytaleDownloader(
    private val baseDirectory: DirectoryProperty,
    private val patchline: Property<String>,
    private val task: Task
) {
    private val url = URI("https://downloader.hytale.com/hytale-downloader.zip").toURL()

    val executable by lazy { dir ->
        val fileName = when (OperatingSystem.current()) {
            OperatingSystem.WINDOWS -> "hytale-downloader-windows-amd64.exe"
            OperatingSystem.LINUX -> "hytale-downloader-linux-amd64"
            else -> throw UnsupportedOperationException("Unsupported operating system")
        }
        val downloader = dir.resolve(fileName)
        if (downloader.exists()) return@lazy downloader

        val target = File.createTempFile("hytale-downloader", ".zip")
        try {
            url.openConnection().getInputStream().use {
                target.outputStream().use(it::copyTo)
            }
            ZipFile(target).use {
                downloader.parentFile.mkdirs()
                downloader.outputStream().use(it.getInputStream(it.getEntry(fileName))::copyTo)
                downloader.setExecutable(true)
            }
            downloader
        } finally {
            target.delete()
        }
    }

    val version by lazy { dir ->
        patchline.finalizeValue()

        for (i in 1..5) {
            val version = exec {
                directory(dir)
                command(executable.absolutePath, "-patchline", patchline.get(), "-print-version")
            }
            if (version.isNotBlank()) {
                if (i > 1) task.logger.info("Hytale version determined: $version")
                return@lazy version
            }
            task.logger.warn("Failed to determine Hytale version, retrying in 1 second...")
            Thread.sleep(1000)
        }

        error("Failed to determine Hytale version after 5 attempts")
    }

    val directory by lazy { dir ->
        val target = dir.resolve(version)
        if (target.exists()) return@lazy target
        dir.listFiles { it.isDirectory() }?.forEach { it.deleteRecursively() }

        val game = dir.resolve("game.zip")
        exec {
            directory(dir)
            command(executable.absolutePath, "-patchline", patchline.get(), "-download-path", game.absolutePath)
        }

        dir.mkdirs()
        ZipFile(game).use {
            val size = Runtime.getRuntime().availableProcessors() * 2
            val lock = Semaphore(size, true)
            for (entry in it.entries()) {
                if (entry.isDirectory) continue

                lock.acquire()
                ForkJoinPool.commonPool().submit {
                    val file = target.resolve(entry.name)
                    file.parentFile.mkdirs()

                    try {
                        it.getInputStream(entry).use {
                            file.outputStream().use(it::copyTo)
                        }
                    } finally {
                        lock.release()
                    }
                }
            }
            lock.acquire(size)
        }
        target
    }

    private val local: ThreadLocal<Boolean> = ThreadLocal.withInitial { false }
    private fun <R> lazy(initializer: (File) -> R) = kotlin.lazy {
        baseDirectory.finalizeValue()
        val dir = baseDirectory.get().asFile
        dir.mkdirs()

        if (local.get()) initializer(dir)
        else FileChannel.open(dir.resolve(".hytale.lock").toPath(), StandardOpenOption.CREATE, StandardOpenOption.WRITE).use {
            val lock = it.acquire()
            local.set(true)
            try {
                initializer(dir)
            } finally {
                lock.release()
                local.remove()
            }
        }
    }

    private fun FileChannel.acquire(): FileLock {
        while (true) {
            try {
                return lock()
            } catch (_: OverlappingFileLockException) {
                task.logger.debug("Overlapping file lock, retrying in 1 second...")
                Thread.sleep(1000)
            }
        }
    }
}
