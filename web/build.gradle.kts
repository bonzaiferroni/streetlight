@file:OptIn(ExperimentalDistributionDsl::class, ExperimentalWasmDsl::class, ExperimentalJsTestDsl::class)

import org.jetbrains.kotlin.gradle.ExperimentalJsTestDsl
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JsMainFunctionExecutionMode
import org.jetbrains.kotlin.gradle.targets.js.dsl.ExperimentalDistributionDsl
import org.jetbrains.kotlin.gradle.targets.js.ir.KotlinJsIrLink
import org.jetbrains.kotlin.gradle.targets.js.testing.KotlinJsTest

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.serialization)
    alias(libs.plugins.jsPlainObjects)
    alias(libs.plugins.dokka)
    alias(libs.plugins.seskar)
}

val standalones = file("standalones.txt").readText()
    .split(",", "\n")
    .map { it.trim() }
    .filter { it.isNotEmpty() }

fun String.capital() = replaceFirstChar { it.uppercase() }

kotlin {
    js {
        useEsModules()
        compilerOptions {
            target.set("es2015")
        }
        browser {
            commonWebpackConfig {
                sourceMaps = true
            }

            test {
                headless = providers.environmentVariable("VIEW_HEADED")
                    .map { headed -> !headed.toBoolean() }
                    .orElse(true)
                chromium()
            }
        }
        binaries.executable()

        standalones.forEach { name ->
            val standalone = compilations.create(name) {
                associateWith(this@js.compilations.getByName("main"))
                defaultSourceSet {
                    kotlin.setSrcDirs(listOf("src/jsStandalone/$name/kotlin"))
                }
            }
            binaries.executable(standalone)
        }

        // promo shots mount views over the test fakes; tools/promo bundles them when a shot is captured
        val promo = compilations.create("promo") {
            associateWith(this@js.compilations.getByName("main"))
            associateWith(this@js.compilations.getByName("test"))
            defaultSourceSet {
                kotlin.setSrcDirs(listOf("src/jsPromo/kotlin"))
            }
        }
        binaries.executable(promo)
    }
    jvm()
    wasmJs {
        binaries.executable()
        browser()
    }
    sourceSets {
        commonMain.dependencies {
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.kotlinx.serialization.cbor)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.datetime)
            implementation(libs.ktor.http)
            implementation(libs.kotlinx.html)
            implementation(kotlinWrappers.css)
            implementation(project(":model"))
            implementation(project(":koala"))
            implementation(project(":kabinet"))

            implementation(project.dependencies.platform(libs.koin.bom))
            implementation(libs.koin.core)
        }

        jsMain.dependencies {
            implementation(libs.kotlinx.html.js)
            implementation(kotlinWrappers.browser)
            implementation(kotlinWrappers.js)
        }

        jsTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
        }

        jvmTest.dependencies {
            implementation(kotlin("test-junit5"))
            implementation(libs.playwright)
        }

        wasmJsMain.dependencies {
        }
    }

    compilerOptions {
        optIn.add("kotlin.uuid.ExperimentalUuidApi")
        // lets a call pass a context parameter by name, as audioMic(model = mic)
        freeCompilerArgs.add("-Xexplicit-context-arguments")
    }
}

tasks.named<KotlinJsTest>("jsBrowserTest") {
    testLogging {
        showStandardStreams = true
    }

    // the generated test.html loads unpinned Mocha, and Mocha 12 breaks the Kotlin test runner's HTML reporter
    val testHtml = layout.buildDirectory.file("kotlinJsTest/dist/test.html")
    doFirst {
        val file = testHtml.get().asFile
        file.writeText(file.readText().replace("unpkg.com/mocha/", "unpkg.com/mocha@10.8.2/"))
    }
}

// the bundling task watches only the entry file, and would keep an old bundle when a module beside it changes
tasks.named("prepareWebpackBundleForKotlinJsTests") {
    inputs.dir(layout.buildDirectory.dir("compileSync/js/test/testDevelopmentExecutable/kotlin"))
        .withPropertyName("testBundle")
}

tasks.named<Test>("jvmTest") {
    useJUnitPlatform()
    dependsOn("prepareWebpackBundleForKotlinJsTests")
    systemProperty("view.dist", layout.buildDirectory.dir("kotlinJsTest/dist").get().asFile.absolutePath)
    testLogging {
        showStandardStreams = providers.gradleProperty("testOutput").isPresent
    }
}

tasks.withType<KotlinJsIrLink>().configureEach {
    val taskName = name
    if ((standalones + "promo").any { taskName.startsWith("compile${it.capital()}") }) {
        compilerOptions.main.set(JsMainFunctionExecutionMode.CALL)
    }
}

listOf("Development", "Production").forEach { mode ->
    tasks.named("jsBrowser${mode}Webpack") {
        standalones.forEach { name ->
            val capital = name.capital()
            dependsOn("js$capital$capital${mode}ExecutableCompileSync")
            inputs.dir(layout.buildDirectory.dir("compileSync/js/$name/$name${mode}Executable/kotlin"))
                .withPropertyName("$name${mode}Bundle")
        }
    }
}

// the package documents appear on the package pages of the API reference
dokka {
    dokkaSourceSets.configureEach {
        includes.from("README.md", fileTree("src") { include("*Main/**/README.md") })
    }
}
