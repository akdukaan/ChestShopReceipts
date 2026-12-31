plugins {
    java
    id("com.gradleup.shadow") version "8.3.6"
}

group = "com.birdflop"
version = "1.0.0"

java {
    toolchain.languageVersion = JavaLanguageVersion.of(21)
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://repo.minebench.de/")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:1.21.1-R0.1-SNAPSHOT")
    compileOnly("com.acrobot.chestshop:chestshop:3.12.2") { isTransitive = false }
    implementation("org.bstats:bstats-bukkit:3.2.1")

    testImplementation("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    testImplementation("org.mockbukkit.mockbukkit:mockbukkit-v1.21:4.116.3")
    testImplementation("com.acrobot.chestshop:chestshop:3.12.2") { isTransitive = false }
    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    // Paper bundles this driver at runtime.
    testRuntimeOnly("org.xerial:sqlite-jdbc:3.47.1.0")
    testRuntimeOnly("org.apache.logging.log4j:log4j-core:2.24.1")
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
}

tasks.processResources {
    val props = mapOf("version" to version)
    inputs.properties(props)
    filesMatching("plugin.yml") { expand(props) }
}

tasks.shadowJar {
    archiveClassifier = ""
    // bStats refuses to run from its original package, so that plugins don't clash over it.
    relocate("org.bstats", "com.birdflop.chestshopreceipts.bstats")
}

tasks.jar {
    enabled = false
}

tasks.assemble {
    dependsOn(tasks.shadowJar)
}

tasks.test {
    systemProperty("bstats.relocatecheck", "false")
    useJUnitPlatform()
}
