# Nothing in the app is looked up by name, and the camera and pose libraries bring their own rules.

# The model runner's native code looks its Java side up by name.
-keep class org.tensorflow.lite.** { *; }
-dontwarn org.tensorflow.lite.**
