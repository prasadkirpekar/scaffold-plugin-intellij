plugins {
    kotlin("jvm") version "1.9.24"
    kotlin("plugin.serialization") version "1.9.24"
    id("org.jetbrains.intellij") version "1.17.4"
}

group = property("pluginGroup") as String
version = property("pluginVersion") as String

repositories {
    mavenCentral()
}

dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.3")
    testImplementation(kotlin("test"))
    testImplementation("org.junit.jupiter:junit-jupiter:5.10.2")
}

intellij {
    version.set(property("platformVersion") as String)
    type.set(property("platformType") as String)
    plugins.set((property("platformPlugins") as String).split(',').filter { it.isNotBlank() })
}

tasks {
    named("buildSearchableOptions") {
        enabled = false
    }

    withType<Test> {
        useJUnitPlatform()
    }

    patchPluginXml {
        sinceBuild.set("241")
        untilBuild.set("251.*")
    }

    runIde {
        jvmArgs = listOf("-Xmx2g")
    }
}

kotlin {
    jvmToolchain(17)
}
