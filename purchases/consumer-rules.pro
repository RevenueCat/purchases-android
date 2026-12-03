# EnumDeserializerWithDefault matches JSON against enum CONSTANT NAMES read reflectively via
# Class.enumConstants (value.name.lowercase()) and silently falls back to a default on mismatch.
# Keep enum constant names so an obfuscated name can't turn into a silent wrong-value bug.
-keepclassmembers enum com.revenuecat.** {
    <fields>;
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# The framework instantiates Parcelables reflectively through the CREATOR field. AOSP's default
# proguard files include an equivalent rule, but apps aren't guaranteed to use them, so be explicit.
-keepclassmembers class com.revenuecat.** implements android.os.Parcelable {
    public static final ** CREATOR;
}

-keep class androidx.lifecycle.DefaultLifecycleObserver
-dontwarn com.google.errorprone.annotations.CanIgnoreReturnValue
-dontwarn com.google.errorprone.annotations.Immutable
-dontwarn com.amazon.**
# Adding temporarily to fix issue after adding kotlin serialization
-dontwarn java.lang.ClassValue

# These rules target kotlinx.serialization 1.5.1 (Kotlin 2.0.21).
# Adding these because when target Android is 14 but compile version is lower than 14 there are r8 issues
# https://github.com/RevenueCat/purchases-android/pull/1606
-keep class kotlinx.serialization.internal.ClassValueParametrizedCache$initClassValue$1 { ** computeValue(java.lang.Class); }
-keep class kotlinx.serialization.internal.ClassValueCache$initClassValue$1 { ** computeValue(java.lang.Class); }

# The org.json package is part of the Android framework, and the framework's copy always wins at
# runtime. However, some apps add org.json:json to their classpath, either explicitly or transitively.
# When this happens, R8 treats it as app code and renames or rewrites its members, so calls end up
# targeting names the framework's classes don't have (NoSuchMethodError/NoSuchFieldError).
# Only the classes the framework ships can be shadowed, so keep the names of those, and only of
# whatever survives shrinking. Members are not listed individually because our dependencies
# (e.g. Play Billing) call into these classes too.
-keepnames class org.json.JSONObject,
                 org.json.JSONArray,
                 org.json.JSONException,
                 org.json.JSONStringer,
                 org.json.JSONTokener { public *; }
