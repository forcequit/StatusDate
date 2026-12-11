# StatusDate — keep components that Android instantiates by class name

-keep class com.statusdate.app.StatusDateApp { *; }
-keep class com.statusdate.app.StatusDateAccessibilityService { *; }
-keep class com.statusdate.app.DateChangeReceiver { *; }
-keep class com.statusdate.app.SettingsActivity { *; }

-keepclassmembers class * extends android.app.Service {
    public <init>();
}
-keepclassmembers class * extends android.content.BroadcastReceiver {
    public <init>();
}
-keepclassmembers class * extends android.app.Application {
    public <init>();
}
-keepclassmembers class * extends android.app.Activity {
    public <init>();
}

# org.json is used for Open-Meteo parsing; keep constructors used via reflection on some R8 paths
-keepclassmembers class org.json.** {
    public <init>(...);
    public *;
}

# View Binding / Material widgets — no special keep needed with consumer rules,
# but never strip layout-referenced IDs via resource shrinking incorrectly.
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
