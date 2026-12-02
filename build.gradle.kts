plugins {
    java
    id("com.diffplug.spotless") version "8.11.0"
}

group = "com.github.kenzisiaufandi"
version = "0.1.0"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://repo.codemc.io/repository/maven-releases/")
    maven("https://repo.opencollab.dev/main/")
}

dependencies {
    val paperApi = "io.papermc.paper:paper-api:26.3.build.270-stable"
    compileOnly(paperApi)
    testImplementation(paperApi)

    compileOnly("com.github.retrooper:packetevents-spigot:2.14.0")
    compileOnly("org.geysermc.floodgate:api:2.2.5-SNAPSHOT")

    implementation("io.github.revxrsal:lamp.common:4.0.1")
    implementation("io.github.revxrsal:lamp.bukkit:4.0.1")

    implementation("com.mysql:mysql-connector-j:26.10.0")
    implementation("org.xerial:sqlite-jdbc:3.54.1.0")
    implementation("redis.clients:jedis:8.1.0")
    implementation("com.zaxxer:HikariCP:7.1.0")

    testImplementation(platform("org.junit:junit-bom:6.1.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testImplementation("org.mockbukkit.mockbukkit:mockbukkit-v26.3:4.126.1")
    testImplementation("io.github.revxrsal:lamp.brigadier:4.0.1")
    testImplementation("com.tngtech.archunit:archunit-junit5:1.5.1")
}

java {
    toolchain.languageVersion = JavaLanguageVersion.of(25)
}

spotless {
    java {
        target("src/**/*.java")
        princeOfSpace()
        removeUnusedImports()
        trimTrailingWhitespace()
        endWithNewline()
    }
}

tasks.compileJava {
    options.encoding = "UTF-8"
    options.release = 25
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    addTestListener(object : TestListener {
        override fun beforeSuite(suite: TestDescriptor) = Unit
        override fun beforeTest(testDescriptor: TestDescriptor) = Unit
        override fun afterTest(testDescriptor: TestDescriptor, result: TestResult) = Unit

        override fun afterSuite(suite: TestDescriptor, result: TestResult) {
            if (suite.parent == null && result.skippedTestCount > 0) {
                throw GradleException(
                    "${result.skippedTestCount} test(s) skipped or aborted. " +
                        "Resolve unsupported mock APIs or unexpected skips instead of accepting coverage gaps."
                )
            }
        }
    })
}

tasks.processResources {
    val pluginVersion = project.version.toString()
    inputs.property("version", pluginVersion)
    filesMatching("paper-plugin.yml") {
        expand("version" to pluginVersion)
    }
}

tasks.jar {
    manifest {
        attributes("Implementation-Version" to project.version.toString())
    }
}

tasks.named("build") {
    dependsOn("spotlessApply")
}

tasks.register("printVersion") {
    description = "Prints the project version for release automation."
    group = "help"
    val projectVersion = project.version.toString()
    doLast {
        println(projectVersion)
    }
}
