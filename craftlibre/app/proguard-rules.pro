-dontwarn org.slf4j.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
# Le code de l appli garde ses noms : les rapports de plantage restent lisibles.
-keep class app.craftlibre.** { *; }
