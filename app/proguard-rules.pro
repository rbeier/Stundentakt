# PRIV-14, ARC-42: Log-Aufrufe fliegen im Release-Build raus, damit keine Paketnamen im
# Systemlog landen. Voraussetzung: proguard-android-optimize.txt (Optimierung aktiv).
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
    public static int e(...);
    public static int wtf(...);
}
