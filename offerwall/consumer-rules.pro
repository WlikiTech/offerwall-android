# Rewardrail Offerwall: rules applied to the app that uses the SDK.

# The wall page calls this bridge by name from JavaScript.
-keepclassmembers class com.rewardrail.offerwall.OfferwallActivity$Bridge {
    @android.webkit.JavascriptInterface <methods>;
}
-keepattributes JavascriptInterface

# The Advertising ID library is optional: no warning when the app does not include it.
-dontwarn com.google.android.gms.ads.identifier.**
