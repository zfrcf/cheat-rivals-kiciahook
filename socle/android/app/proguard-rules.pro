# Le pont JavaScript doit garder ses noms de méthodes.
-keepclassmembers class app.socle.apprendre.MainActivity$Natif {
    @android.webkit.JavascriptInterface <methods>;
}
