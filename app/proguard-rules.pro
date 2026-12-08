# Bridge JavaScript usato dalla WebView (i metodi @JavascriptInterface
# vengono chiamati per nome dal JS iniettato e non devono essere offuscati).
# Vale per tutti i bridge (WebView del sito e mappa).
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keepattributes JavascriptInterface

# jsoup: dipendenze opzionali non presenti su Android
-dontwarn org.jspecify.annotations.**
-dontwarn com.google.re2j.**
