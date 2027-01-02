# El código nativo busca estas clases y sus campos por nombre.
-keep class com.k2fsa.sherpa.onnx.** { *; }
-keep class com.google.ai.edge.litertlm.** { *; }

# Partes opcionales de la librería de PDF que no se usan.
-dontwarn com.gemalto.jp2.**
-dontwarn org.bouncycastle.**
