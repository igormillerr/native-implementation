plugins {
    application
}

repositories {
    mavenCentral()
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

application {
    mainClass.set("org.example.Main")
}

dependencies {
    testImplementation("org.junit.jupiter:junit-jupiter-api:5.10.1")
    testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine:5.10.1")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.10.1")
}

val exampleSource = file("src/test/native/example.c")
val exampleLibrary = layout.buildDirectory.file("native/${System.mapLibraryName("example")}").get().asFile
val nativeAccess = "--enable-native-access=ALL-UNNAMED"

val buildExample by tasks.registering(Exec::class) {
    group = "build"
    description = "Compile the example library with Clang"
    inputs.file(exampleSource)
    outputs.file(exampleLibrary)
    val shared = if (System.getProperty("os.name").startsWith("Mac")) "-dynamiclib" else "-shared"
    commandLine("clang", "-std=c11", shared, "-fPIC", exampleSource, "-o", exampleLibrary)
}

tasks.test {
    dependsOn(buildExample)
    inputs.file(exampleLibrary)
    systemProperty("example.library", exampleLibrary.absolutePath)
    jvmArgs(nativeAccess)
    useJUnitPlatform()
}

tasks.named<JavaExec>("run") {
    dependsOn(buildExample)
    systemProperty("example.library", exampleLibrary.absolutePath)
    jvmArgs(nativeAccess)
}
