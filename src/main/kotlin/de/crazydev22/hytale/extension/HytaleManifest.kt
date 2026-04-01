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
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Nested
import org.gradle.api.tasks.Optional

class HytaleManifest {
    constructor() : this(null)
    private constructor(parent : HytaleManifest?) {
        this.parent = parent
    }

    private val parent: HytaleManifest?
    private var _group: String? = null
    private var _version: String? = null

    @get:Input
    @get:Optional
    var group: String?
        get() = _group ?: parent?.group
        set(value) {
            assert(value != null) { "group must not be null" }
            assert(!value!!.contains(':')) { "Invalid group: $value" }
            _group = value
        }

    @get:Input
    var name: String? = null
        set(value) {
            assert(value != null) { "name must not be null" }
            assert(!value!!.contains(':')) { "Invalid name: $value" }
            field = value
        }

    @get:Input
    var main: String = ""
        get() = field.ifEmpty { error("main must not be null") }
        set(value) {
            //TODO verify
            field = value
        }

    @get:Input
    @get:Optional
    var version: String?
        get() = _version ?: parent?.version
        set(value) {
            assert(value != null) { "version must not be null" }
            assert(value!!.matches(SEMVER)) { "Invalid version: $value" }
            _version = value
        }

    @get:Input
    @get:Optional
    var serverVersion: String? = null

    @get:Input
    @get:Optional
    var description: String? = null
    @get:Input
    @get:Optional
    var website: String? = null
    @get:Nested
    var authors: MutableList<Author> = mutableListOf()

    @get:Input
    val dependencies: MutableMap<String, String> = mutableMapOf()
    @get:Input
    val optionalDependencies: MutableMap<String, String> = mutableMapOf()
    @get:Input
    val loadBefore: MutableMap<String, String> = mutableMapOf()

    @get:Input
    var disabledByDefault: Boolean = false
    @get:Input
    var includesAssetPack: Boolean = false

    @get:Nested
    val subPlugins: MutableList<HytaleManifest> = mutableListOf()

    fun author(builder: Action<Author>) {
        val author = Author()
        builder.execute(author)
        authors.add(author)
    }

    @JvmOverloads
    fun dependency(name: String, version: String = "*") {
        assert(name.count { it == ':' } == 1) { "Invalid name: $name" }
        dependencies[name] = version
    }

    @JvmOverloads
    fun optionalDependency(name: String, version: String = "*") {
        assert(name.count { it == ':' } == 1) { "Invalid name: $name" }
        optionalDependencies[name] = version
    }

    @JvmOverloads
    fun loadBefore(name: String, version: String = "*") {
        assert(name.count { it == ':' } == 1) { "Invalid name: $name" }
        loadBefore[name] = version
    }

    fun subPlugin(builder: Action<HytaleManifest>) {
        val sub = HytaleManifest(this)
        builder.execute(sub)
        subPlugins.add(sub)
    }

    fun validate(depVersion: String): HytaleManifest {
        val subPlugin = parent != null
        assert(subPlugin || _group?.contains(':') ?: false) { "Invalid group: $_group" }
        assert(name == null || name!!.isNotBlank() || name!!.contains(':')) { "Invalid name: $name" }
        assert(subPlugin || _version?.matches(SEMVER) ?: false) { "Invalid version: $_version" }
        if (serverVersion == null) serverVersion = ">=$depVersion"
        for (name in dependencies.keys)
            assert(name.count { it == ':' } == 1) { "Invalid dependency name: $name" }
        for (name in optionalDependencies.keys)
            assert(name.count { it == ':' } == 1) { "Invalid optional dependency name: $name" }
        for (name in loadBefore.keys)
            assert(name.count { it == ':' } == 1) { "Invalid loadBefore name: $name" }
        for (sub in subPlugins)
            sub.validate(depVersion)
        return this
    }

    fun serialize(): Map<String, Any> {
        val json = mutableMapOf<String, Any>()
        _group.add(json, "Group")
        name.add(json, "Name")
        main.add(json, "Main")

        _version.add(json, "Version")
        serverVersion.add(json, "ServerVersion")

        description.add(json, "Description")
        website.add(json, "Website")
        authors.add(json, "Authors", Author::serialize)

        dependencies.add(json, "Dependencies")
        optionalDependencies.add(json, "OptionalDependencies")
        loadBefore.add(json, "LoadBefore")

        if (disabledByDefault) json["DisabledByDefault"] = true
        if (includesAssetPack) json["IncludesAssetPack"] = true

        subPlugins.add(json, "SubPlugins", HytaleManifest::serialize)
        return json
    }

    data class Author(
        @get:Input
        @get:Optional
        var name: String? = null,
        @get:Input
        @get:Optional
        var email: String? = null,
        @get:Input
        @get:Optional
        var url: String? = null
    ) {
        fun serialize(): Map<String, Any> {
            val json = mutableMapOf<String, Any>()
            name.add(json, "Name")
            email.add(json, "Email")
            url.add(json, "Url")
            return json
        }
    }

    companion object {
        private val SEMVER = "^(0|[1-9]\\d*)\\.(0|[1-9]\\d*)\\.(0|[1-9]\\d*)(?:-((?:0|[1-9]\\d*|\\d*[a-zA-Z-][0-9a-zA-Z-]*)(?:\\.(?:0|[1-9]\\d*|\\d*[a-zA-Z-][0-9a-zA-Z-]*))*))?(?:\\+([0-9a-zA-Z-]+(?:\\.[0-9a-zA-Z-]+)*))?$".toRegex()

        private fun <T : Any> Map<String, T>.add(obj: MutableMap<String, Any>, name: String) {
            if (isEmpty()) return
            obj[name] = toMutableMap()
        }

        private inline fun <T : Any> List<T>.add(obj: MutableMap<String, Any>, name: String, builder: (T) -> Any? = { it }) {
            if (isEmpty()) return
            val list = ArrayList<Any>(size)
            for (value in this) {
                list += builder(value) ?: continue
            }
            if (list.isEmpty()) return
            obj[name] = list
        }

        private inline fun <T : Any> T?.add(obj: MutableMap<String, Any>, name: String, builder: T.() -> Any? = { this }) {
            if (this == null) return
            obj[name] = builder() ?: return
        }
    }
}
