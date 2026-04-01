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

import java.util.*

internal inline fun exec(builder: ProcessBuilder.() -> Unit): String {
    var multiLine = false
    var lastLine: String? = null
    val process = ProcessBuilder().apply(builder).start()
    val stdout = Thread.ofVirtual().start {
        Scanner(process.inputStream).use {
            while (it.hasNextLine()) {
                val line = it.nextLine()
                if (lastLine == null) {
                    lastLine = line
                    continue
                }
                if (!multiLine) {
                    multiLine = true
                    println(lastLine)
                }

                lastLine = line
                println(line)
            }
        }
    }

    val stderr = Thread.ofVirtual().start {
        Scanner(process.errorStream).use {
            while (it.hasNextLine())
                println(it.nextLine())
        }
    }

    try {
        process.waitFor()
    } finally {
        stdout.interrupt()
        stderr.interrupt()
    }
    return lastLine ?: ""
}
