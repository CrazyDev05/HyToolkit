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

import de.crazydev22.hytale.extension.HytaleManifest
import groovy.json.JsonOutput
import org.gradle.api.DefaultTask
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.*
import javax.inject.Inject

@CacheableTask
abstract class GenerateManifestTask @Inject constructor(
    @get:Nested
    val manifest: Provider<HytaleManifest>,
    @get:Input
    val depVersion: Provider<String>
) : DefaultTask() {

    @get:OutputFile
    abstract val output: RegularFileProperty

    init {
        group = "hytale"
        description = "Generates the manifest.json file"
    }

    @TaskAction
    fun generate() {
        val config = manifest.get()
        config.validate(depVersion.get())

        val output = output.asFile.get()
        output.parentFile?.mkdirs()
        output.writeText(JsonOutput.prettyPrint(JsonOutput.toJson(config.serialize())))
    }
}
