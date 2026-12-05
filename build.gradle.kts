/*
 * SPDX-FileCopyrightText: 2025 NewPipe e.V. <https://newpipe-ev.de>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

plugins {
    alias(libs.plugins.google.protobuf) apply false
    alias(libs.plugins.jetbrains.kotlin.jvm) apply false
    alias(libs.plugins.vanniktech.maven.publish) apply false
}

group = "io.github.skytubeteam"

// Releases are published from a tag: pass -PreleaseVersion=<tag> (e.g. v0.28.0).
// A leading "v" is stripped because Maven Central versions conventionally omit it.
// -Psnapshot=true publishes a commit-hash based snapshot instead.
val snapshot = providers.gradleProperty("snapshot")
    .map { it.isEmpty() || it.toBoolean() }
    .orElse(false)
val commitHash = providers.exec {
    commandLine("git", "rev-parse", "--short", "HEAD")
}.standardOutput.asText.map { it.trim() }
version = if (snapshot.get()) {
    "${commitHash.get()}-SNAPSHOT"
} else {
    providers.gradleProperty("releaseVersion")
        .orElse("0.27.1")
        .get()
        .removePrefix("v")
}

allprojects {
    apply(plugin = "java-library")

    group = rootProject.group
    version = rootProject.version

    tasks.withType<JavaCompile> {
        options.encoding = Charsets.UTF_8.toString()
    }

    extensions.configure<JavaPluginExtension> {
        toolchain {
            languageVersion.set(JavaLanguageVersion.of(17))
        }
    }
}

subprojects {
    // https://discuss.gradle.org/t/best-approach-gradle-multi-module-project-generate-just-one-global-javadoc/18657/21
    // Fixes unknown tag @implNote; the other two were added precautionary
    tasks.withType<Javadoc>().configureEach {
        (options as StandardJavadocDocletOptions).apply {
            encoding = Charsets.UTF_8.toString()
            links = listOf("https://docs.oracle.com/javase/17/docs/api/")
            tags = listOf(
                "apiNote:a:API Note:",
                "implSpec:a:Implementation Requirements:",
                "implNote:a:Implementation Note:"
            )
        }
    }
}

tasks.register<Javadoc>("aggregatedJavadocs") {
    group = "documentation"
    description = "Generates aggregated Javadocs for all subprojects."
    (options as StandardJavadocDocletOptions).apply {
        encoding = Charsets.UTF_8.toString()
        links = listOf("https://docs.oracle.com/javase/11/docs/api/")
        title = "NewPipe Extractor ${rootProject.version}"
        tags = listOf(
            "apiNote:a:API Note:",
            "implSpec:a:Implementation Requirements:",
            "implNote:a:Implementation Note:"
        )
    }

    dependsOn(subprojects.map { it.tasks.named("classes") })

    subprojects.forEach { proj ->
        proj.extensions.findByType(JavaPluginExtension::class.java)?.sourceSets?.getByName("main")?.let { main ->
            source(main.allJava)
            classpath += main.output + proj.configurations.getByName("compileClasspath")
        }
    }
}
