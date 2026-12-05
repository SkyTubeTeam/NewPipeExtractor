/*
 * SPDX-FileCopyrightText: 2025 NewPipe e.V. <https://newpipe-ev.de>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

plugins {
    alias(libs.plugins.jetbrains.kotlin.jvm)
    alias(libs.plugins.vanniktech.maven.publish)
}

kotlin {
    explicitApi()
}

mavenPublishing {
    coordinates("io.github.skytubeteam", "timeago-parser", version.toString())

    // Upload to the Central Portal and release the deployment automatically in one step.
    publishToMavenCentral(automaticRelease = true)
    signAllPublications()

    pom {
        name.set("NewPipe Extractor Timeago Parser")
        description.set("Relative time parsing used by NewPipe Extractor")
        url.set("https://github.com/SkyTubeTeam/NewPipeExtractor")

        licenses {
            license {
                name.set("GNU GENERAL PUBLIC LICENSE, Version 3")
                url.set("https://www.gnu.org/licenses/gpl-3.0.txt")
                distribution.set("https://www.gnu.org/licenses/gpl-3.0.txt")
            }
        }

        scm {
            url.set("https://github.com/SkyTubeTeam/NewPipeExtractor")
            connection.set("scm:git:git://github.com/SkyTubeTeam/NewPipeExtractor.git")
            developerConnection.set("scm:git:ssh://git@github.com:SkyTubeTeam/NewPipeExtractor.git")
        }

        developers {
            developer {
                id.set("skytubeteam")
                name.set("SkyTube Team")
                email.set("skytubeteam@users.noreply.github.com")
                url.set("https://github.com/SkyTubeTeam")
            }
        }
    }
}
