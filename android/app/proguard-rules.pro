
# Model Firestore dibaca lewat refleksi (toObject): jangan diacak atau dibuang.
-keep class com.jasagambar.app.data.** { *; }
-keepattributes Signature,*Annotation*
