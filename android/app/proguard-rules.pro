
# Model Firestore dibaca lewat refleksi (toObject): jangan diacak atau dibuang.
-keep class com.jasagambar.app.data.** { *; }
-keepattributes Signature,*Annotation*

# Credential Manager (login Google): penyedia Play Services dimuat lewat refleksi.
# Tanpa aturan ini, build rilis (R8) gagal login dengan "No credentials available".
-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
