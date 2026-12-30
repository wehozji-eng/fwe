# Usuń wszystkie niepotrzebne klasy i metody
-dontoptimize
-dontobfuscate
-keepclassmembers class * {
    public <init>(...);
}
-keep class com.tracker.** { *; }
