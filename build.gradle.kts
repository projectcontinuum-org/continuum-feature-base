plugins {
    id("org.jreleaser") version "1.23.0" apply false
}

// JVM flags for every module's test JVM, set once here so no module repeats them. They silence JDK 25
// notices that come from third-party libraries and cannot be fixed in this repository. The flag list
// mirrors the one in continuum-platform-core/build.gradle.kts.
val testJvmFlags = listOf(
  // snappy-java loads its native library through System::load, which JDK 25 reports as a restricted method.
  "--enable-native-access=ALL-UNNAMED",
  // Mockito (ByteBuddy) attaches an agent to the running JVM; JDK 25 warns about dynamic agent loading unless allowed.
  "-XX:+EnableDynamicAgentLoading",
  // With the Mockito agent appended to the boot classpath, class-data sharing prints "Sharing is only supported
  // for boot loader classes"; turning sharing off removes the notice.
  "-Xshare:off",
)

allprojects {
  tasks.withType<Test>().configureEach {
    jvmArgs(testJvmFlags)
  }
}
