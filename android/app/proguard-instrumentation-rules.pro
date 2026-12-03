# Rules for a release build that is instrumented on a device.
#
# The instrumented tests run *inside* the application process, and the test
# framework is written in Kotlin. R8 would shrink the Kotlin runtime down to
# the classes the application itself uses, which makes the framework fail
# with `NoClassDefFoundError`. This variant keeps the runtime intact so the
# shipping code path can be exercised on real hardware.
#
# The build is selected with `-Pzarc.testBuildType=release`; the ordinary
# release artifact does not include these rules and stays lean.
-keep class kotlin.** { *; }
-keep class kotlinx.** { *; }
-dontwarn kotlin.**
-dontwarn javax.annotation.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn org.junit.**

# The instrumented tests address the gallery and the core repositories
# directly, with the exact signatures they were compiled against. R8 is free
# to rewrite a constructor (access widening, class merging) or to drop a
# member it believes nothing calls in the shipping artifact, which the test
# package cannot follow - it has no mapping file. The classes the tests call
# keep their names, members and constructions here; the `**` also covers the
# nested data classes (BackupRepository.Result, VaultRepository
# .RotationOutcome), whose getters the tests use. The ordinary release build
# does not include these rules and stays lean.
-keep class com.zarc.vault.gallery.** { *; }
-keep class com.zarc.vault.archive.** { *; }
-keep class com.zarc.vault.core.** { *; }
-keep class com.zarc.vault.keystore.** { *; }
