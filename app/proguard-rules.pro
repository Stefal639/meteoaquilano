# Bridge JavaScript usato dalla WebView (i metodi @JavascriptInterface
# vengono chiamati per nome dal JS iniettato e non devono essere offuscati).
-keepclassmembers class it.meteoaquilano.app.web.AppJsBridge {
    @android.webkit.JavascriptInterface <methods>;
}
-keepattributes JavascriptInterface

# jsoup: dipendenze opzionali non presenti su Android
-dontwarn org.jspecify.annotations.**
-dontwarn com.google.re2j.**
