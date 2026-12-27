plugins {
    java
    id("xyz.jpenilla.run-paper") version "2.3.1"
}

group = "com.ucucraft"
version = "0.9.0"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://maven.maxhenkel.de/repository/public")
    maven("https://repo.mikeprimm.com/")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:26.4.1.build.90-beta")
    // Optional soft dependency: only used if Simple Voice Chat is installed.
    compileOnly("de.maxhenkel.voicechat:voicechat-api:2.6.27")
    // Optional soft dependency: the starting places on the web map.
    compileOnly("us.dynmap:dynmap-api:3.4-beta-3@jar")
    // Optional soft dependency: the tab list's country tag, rating colour and AFK mark.
    if (file("../ucucraft-countries").isDirectory) {
        compileOnly("com.ucucraft:ucucraft-countries:0.9.0")
    } else {
        compileOnly(files("libs/ucucraft-countries-0.9.0.jar"))
    }
    testImplementation("io.papermc.paper:paper-api:26.4.1.build.90-beta")
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

tasks {
    compileJava {
        options.encoding = "UTF-8"
        options.release.set(25)
    }
    processResources {
        val props = mapOf("version" to project.version)
        inputs.properties(props)
        filesMatching("plugin.yml") {
            expand(props)
        }
    }
    test {
        useJUnitPlatform()
    }
    runServer {
        minecraftVersion("26.4.1")
    }
}
