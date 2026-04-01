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
package de.crazydev22.hytale.extension

import org.gradle.api.Action
import org.gradle.api.Project
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.model.ObjectFactory
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.kotlin.dsl.newInstance
import javax.inject.Inject

abstract class HytaleConfiguration @Inject constructor(
    factory: ObjectFactory
) {

    val manifest = HytaleManifest()
    val server = factory.newInstance<Server>()

    /**
     * Hytale patchline to use
     * Available: `release`, `pre-release`
     * Default: `release`
     */
    abstract val patchline: Property<String>

    /**
     * Maven dependency version
     * Default: `latest.release`
     */
    abstract val version: Property<String>

    init {
        patchline.convention("release")
        version.convention("latest.release")
    }

    fun manifest(action: Action<HytaleManifest>) {
        action.execute(manifest)
    }

    fun server(action: Action<Server>) {
        action.execute(server)
    }

    abstract class Server @Inject constructor(project: Project) {

        abstract val allowOp: Property<Boolean>
        abstract val disableSentry: Property<Boolean>
        abstract val includeLocalMods: Property<Boolean>

        abstract val runDirectory: DirectoryProperty

        abstract val sessionToken: Property<String>
        abstract val identityToken: Property<String>
        abstract val bootCommands: ListProperty<String>

        abstract val useDownloader: Property<Boolean>
        abstract val downloaderDirectory: DirectoryProperty

        init {
            allowOp.convention(false)
            disableSentry.convention(true)
            includeLocalMods.convention(false)

            runDirectory.convention(project.layout.projectDirectory.dir("run"))

            useDownloader.convention(true)
            downloaderDirectory.convention(project.layout.buildDirectory.dir("hytale"))

            bootCommands.convention(listOf("auth login device"))
        }
    }
}
