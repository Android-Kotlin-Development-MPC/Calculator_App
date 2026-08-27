# Proguard rules for Glass Calculator
-keepattributes *Annotation*

# Keep ViewBinding generated classes
-keep class com.glasscalc.calculator.databinding.** { *; }
-keep class com.glasscalc.calculator.BuildConfig { *; }
