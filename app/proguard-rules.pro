# Tutor Virtual ESUCAR - ProGuard / R8 rules
-keepattributes Signature
-keepattributes *Annotation*
-keep class cl.esucar.tutorvirtual.data.remote.dto.** { *; }
-keep class cl.esucar.tutorvirtual.domain.model.** { *; }
