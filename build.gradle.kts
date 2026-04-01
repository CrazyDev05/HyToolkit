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
plugins {
    `kotlin-dsl`
    `java-gradle-plugin`
    id("com.gradle.plugin-publish") version "2.0.0"
    id("com.diffplug.spotless") version "8.1.0"
}

group = "de.crazydev22"
version = "0.1.1"

repositories {
    gradlePluginPortal()
}

dependencies {
    testImplementation(kotlin("test"))
}

kotlin {
    jvmToolchain(24)
}

gradlePlugin {
    website = "https://github.com/CrazyDev05/HyToolkit"
    vcsUrl = "https://github.com/CrazyDev05/HyToolkit"

    plugins {
        register("hytoolkit") {
            id = "de.crazydev22.hytoolkit"
            implementationClass = "de.crazydev22.hytale.HyToolkitPlugin"
            displayName = "HyToolkit Gradle Plugin"
            description = "An unofficial Gradle plugin for hytale mod development"
            tags = listOf("hytale", "hytale-development")
        }
    }
}

tasks.test {
    useJUnitPlatform()
}

spotless.kotlin {
    endWithNewline()
    trimTrailingWhitespace()
    licenseHeaderFile(file(".github/HEADER"))
        .updateYearWithLatest(true)
}

spotless.kotlinGradle {
    endWithNewline()
    trimTrailingWhitespace()
    licenseHeaderFile(file(".github/HEADER"), "(plugins )")
        .updateYearWithLatest(true)
}
