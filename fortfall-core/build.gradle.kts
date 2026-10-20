plugins {
    id("java")
}

group = "io.github.andrew_pavlov_ua"
version = "1.0.0"

repositories {
    maven(url = "https://repo.papermc.io/repository/maven-public/") {
        name = "papermc"
    }
    mavenCentral()
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

val jars = "../.cache/jars"

dependencies {
    compileOnly("io.papermc.paper:paper-api:26.2.build.132-stable")
    // Compiled against the exact pinned server jars (see ../plugins.lock).
    compileOnly(files("$jars/GriefPrevention-16.18.7.jar", "$jars/nuvotifier-bukkit-3.3.6-dist.jar", "$jars/VaultUnlocked-2.20.3.jar", "$jars/AuthMe-6.0.1-Paper.jar", "$jars/DonutOrders-1.9.2.jar", "$jars/Floodgate-Spigot-2.2.5-b141.jar",
        "$jars/EssentialsX-2.22.1-dev+27-e70bdb8.jar", "$jars/EssentialsXSpawn-2.22.1-dev+27-e70bdb8.jar", "$jars/SmartSpawner-1.8.3.jar", "$jars/PlaceholderAPI-2.12.3.jar", "$jars/AuctionHouse-1.5.6.jar"))

    testImplementation("io.papermc.paper:paper-api:26.2.build.132-stable")
    testImplementation(platform("org.junit:junit-bom:5.13.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
}
