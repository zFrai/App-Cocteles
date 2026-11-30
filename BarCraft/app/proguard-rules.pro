# Reglas de R8 para la build de release (#76).
# Room, Firebase, Coil, Compose y AndroidX traen sus propias reglas (consumer rules) en sus librerías.
# Los modelos de Firestore se convierten a mano (data/remote/FirestoreMappers.kt), sin reflexión,
# así que no necesitan reglas de "keep".

# Los nombres de los enum se guardan como texto (p. ej. el tema elegido, AppTheme.name, en
# SettingsStore). Si R8 los renombrara, al actualizar la app se perdería lo guardado.
-keepclassmembers enum com.barcraft.app.** {
    <fields>;
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Trazas de error legibles en Play Console (con el archivo mapping.txt).
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Entidades de Room: el esquema exportado (app/schemas) usa los nombres de los campos.
-keep class com.barcraft.app.data.local.entity.** { *; }
