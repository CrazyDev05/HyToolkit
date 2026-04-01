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

import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.JavaExec
import java.net.URI
import java.nio.file.Files

abstract class GenerateSourcesTask : JavaExec() {

    @get:InputFile
    abstract val serverJarFile: RegularFileProperty
    @get:Input
    abstract val serverJarIdentifier: Property<ModuleComponentIdentifier>
    @get:InputDirectory
    abstract val hytaleCache: DirectoryProperty

    init {
        group = "hytale"
        description = "Decompiles Hytale to a source jar to provide better IDE indexing"
    }

    override fun exec() {
        val cache = hytaleCache.get().asFile
        val vineflower = cache.resolve("vineflower.jar")

        if (!vineflower.exists()) {
            logger.lifecycle("Downloading Vineflower...")
            Files.copy(URI(fernflowerUrl).toURL().openStream(), vineflower.toPath())
        }

        val id = serverJarIdentifier.get()
        val path = "m2/${id.group.replace('.', '/')}/${id.module}/${id.version}/${id.module}-${id.version}"
        val serverJarFile = serverJarFile.get().asFile

        classpath(vineflower)
        args(
            "--only=com/hypixel",
            serverJarFile.absolutePath,
            cache.resolve("$path-sources.jar").absolutePath,
        )

        isIgnoreExitValue = true
        super.exec()

        val pomDep = project.dependencies.create(id.group + ":" + id.module + ":" + id.version + "@pom")
        val pomCfg = project.configurations.detachedConfiguration(pomDep).apply {
            isCanBeConsumed = false
            isCanBeResolved = true
            isTransitive = false
        }

        serverJarFile.copyTo(cache.resolve("$path.jar"), overwrite = true)
        pomCfg.singleFile.copyTo(cache.resolve("$path.pom"), overwrite = true)
    }

    companion object {
        private val fernflowerUrl =
            "https://github.com/Vineflower/vineflower/releases/download/1.11.2/vineflower-1.11.2-slim.jar"
    }
}
