plugins {
    `java-library`
}

group = "com.eventforge"
version = "1.0.0-SNAPSHOT"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
    withSourcesJar()
}

tasks.named<Javadoc>("javadoc") {
    enabled = false
}

repositories {
    mavenCentral()
    maven {
        url = uri("https://repo.papermc.io/repository/maven-public/")
    }
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:26.3.build.49-alpha")
    compileOnly("org.xerial:sqlite-jdbc:3.55.0.0")
    testImplementation("org.xerial:sqlite-jdbc:3.55.0.0")
    testImplementation("io.papermc.paper:paper-api:26.3.build.49-alpha")
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.3")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.11.3")
}

tasks.named<JavaCompile>("compileJava") {
    options.encoding = "UTF-8"
    options.release.set(25)
    options.compilerArgs.add("-parameters")
}

tasks.named<Test>("test") {
    useJUnitPlatform()
    testLogging {
        events("passed", "skipped", "failed")
    }
    jvmArgs = listOf("--enable-native-access=ALL-UNNAMED")
}

tasks.named<Jar>("jar") {
    manifest {
        attributes(
            "Main-Class" to "com.eventforge.bootstrap.EventForgePlugin",
            "Implementation-Version" to version.toString()
        )
    }
    from(sourceSets.main.get().output)
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}



