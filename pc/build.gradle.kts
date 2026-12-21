// Čtečka pro počítač (viz CTI-ME.md). Samostatný projekt: do aplikace pro Android TV se nedostane
// a sestavení na GitHubu o něm neví.
//
//   ..\gradlew.bat -p pc installDist     → pc/build/install/recaption-pc
//
// Logika titulků se nepřepisuje: překládá se přímo složka `core` z aplikace (je bez Androidu).
plugins {
    kotlin("jvm") version "2.0.21"
    application
}
repositories { mavenCentral() }
// JNA: pruh na obrazovce potřebuje od Windows polohu okna hry a průchod myši skrz pruh
// zxing: čtvereček (QR kód) se stránkou pro telefon při spárování s PS5 (stejná knihovna jako v aplikaci)
dependencies {
    testImplementation(kotlin("test"))
    implementation("net.java.dev.jna:jna-platform:5.14.0")
    implementation("com.google.zxing:core:3.5.3")
}
kotlin {
    jvmToolchain(17)
    sourceSets["test"].kotlin.srcDir("tests")
    sourceSets["main"].kotlin.srcDirs(rootDir.resolve("../app/src/main/java/cz/recaption/core"), "src")
}
application { mainClass.set("cz.recaption.pc.MainKt") }

tasks.processResources {
    val run = providers.environmentVariable("GITHUB_RUN_NUMBER").orElse("0").get()
    val sha = providers.environmentVariable("GITHUB_SHA").orElse("local").get()
    inputs.property("pcRun", run)
    inputs.property("pcSha", sha)
    filesMatching("pc-build.txt") {
        filter { line -> line.replace("@PC_RUN@", run).replace("@PC_SHA@", sha) }
    }
}
