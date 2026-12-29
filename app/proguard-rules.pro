# The libraries bring their own rules; the app itself uses no reflection.

# The barcode scanner creates its parts by reflection. The rule of its library keeps these classes but not their
# constructors, which R8 then removes since Android Gradle Plugin 9, and the app crashes when the scanner opens.
-keep class * implements com.google.firebase.components.ComponentRegistrar { <init>(); }
