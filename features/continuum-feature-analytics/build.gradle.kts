plugins {
    id("org.projectcontinuum.feature")
}

group = "org.projectcontinuum.feature.analytics"
description = "Continuum Feature Analytics - A feature for collecting and analyzing feature usage data in the Continuum platform."
version = property("featureVersion").toString()

// get continuum platform version from root project properties
val continuumPlatformVersion = property("continuumPlatformVersion").toString()
val kotlinScriptingVersion = "2.2.21"

continuum {
    continuumVersion.set(continuumPlatformVersion)
}

dependencies {
    // Kotlin scripting dependencies
    implementation("org.jetbrains.kotlin:kotlin-stdlib:$kotlinScriptingVersion")
    implementation("org.jetbrains.kotlin:kotlin-reflect:$kotlinScriptingVersion")
    implementation("org.jetbrains.kotlin:kotlin-script-runtime:$kotlinScriptingVersion")
    implementation("org.jetbrains.kotlin:kotlin-scripting-common:$kotlinScriptingVersion")
    implementation("org.jetbrains.kotlin:kotlin-scripting-jsr223:$kotlinScriptingVersion")
    implementation("org.jetbrains.kotlin:kotlin-compiler-embeddable:$kotlinScriptingVersion")

    // FreeMarker template engine
    implementation("org.freemarker:freemarker:2.3.32")
}

// The flow API source is shipped as a resource: the node reports it to the workbench so the script editor knows it.
tasks.processResources {
    from("src/main/kotlin/org/projectcontinuum/feature/base/analytics/node/ScriptFlowVariables.kt") {
        into("script-context")
    }
}
