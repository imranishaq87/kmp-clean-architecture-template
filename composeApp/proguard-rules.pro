# R8 rules for release builds (on top of proguard-android-optimize.txt).
#
# Nothing extra is needed today: Koin is wired with constructor references, and kotlinx.serialization,
# coroutines, lifecycle and Compose ship their own consumer rules inside their libraries.
#
# Add rules here only for code reached by reflection, for example classes created by name or
# libraries that ask for them in their docs. Check a release build on a device after changing them.
