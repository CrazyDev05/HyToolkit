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

import de.crazydev22.hytale.extension.HytaleConfiguration
import de.crazydev22.hytale.tasks.GenerateManifestTask
import de.crazydev22.hytale.tasks.GenerateSourcesTask
import de.crazydev22.hytale.tasks.RunServerTask
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.Configuration
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.jvm.tasks.Jar
import org.gradle.kotlin.dsl.create
import org.gradle.kotlin.dsl.named
import org.gradle.kotlin.dsl.register
import org.gradle.language.jvm.tasks.ProcessResources

open class HyToolkitPlugin : Plugin<Project> {
    override fun apply(target: Project): Unit = with(target) {
        val cache = project.layout.buildDirectory.dir("hytale").get().asFile
        val extension = extensions.create<HytaleConfiguration>("hytale")
        val configuration = configurations.create("hytaleServer") {
            isCanBeConsumed = false
            isCanBeResolved = true
        }

        configurations.getAt("compileOnly").extendsFrom(configuration)
        configurations.getAt("testCompileOnly").extendsFrom(configuration)

        val manifest = tasks.register<GenerateManifestTask>("generateManifest",
            provider {
                extension.manifest.group = extension.manifest.group ?: group.toString()
                extension.manifest.version = extension.manifest.version ?: version.toString()
                extension.manifest.name = extension.manifest.name ?: name
                extension.manifest
            },
            provider { configuration.resolvedId.version }
        )

        manifest.configure {
            output.set(layout.buildDirectory.file("resources/hytale/manifest.json"))
        }

        tasks.named<ProcessResources>("processResources").configure {
            dependsOn(manifest)
            from(manifest.map { it.output })
        }

        val sources = tasks.register<GenerateSourcesTask>("generateSources")
        sources.configure {
            serverJarFile.fileProvider(provider { configuration.resolved.file })
            serverJarIdentifier.set(provider { configuration.resolvedId })
            hytaleCache.set(cache)
        }

        val archiveTaskName = if (tasks.names.contains("shadowJar")) "shadowJar" else "jar"
        val jarTask = tasks.named(archiveTaskName, Jar::class.java)
        tasks.register<RunServerTask>("runServer", configuration, extension).configure {
            jarFile.set(jarTask.flatMap { it.archiveFile })
        }

        afterEvaluate {
            repositories.maven {
                name = "hytale-sources"
                url = cache.resolve("m2").toURI()
            }

            repositories.maven {
                name = "hytale-${extension.patchline.get()}"
                url = uri("https://maven.hytale.com/${extension.patchline.get()}")
            }

            dependencies.add(configuration.name, "com.hypixel.hytale:Server:${extension.version.get()}")
        }
    }

    private val Configuration.resolved get() = incoming.artifacts.single()
    private val Configuration.resolvedId get() = resolved.id.componentIdentifier as ModuleComponentIdentifier
}
