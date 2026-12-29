package ir.hamrahyar.app.reminders
import android.content.Context
import android.media.RingtoneManager
import android.net.Uri
import androidx.core.content.FileProvider
import java.security.MessageDigest
/** Local presets; Android notification channels are immutable after creation. */
object ReminderAudioSettings {
 const val SOUND_NOTIFICATION="notification"; const val SOUND_RINGTONE="ringtone"; const val SOUND_ALARM="alarm"; const val SOUND_SILENT="silent"; const val SOUND_CUSTOM="custom"
 const val VIBRATION_DEFAULT="default"; const val VIBRATION_SHORT="short"; const val VIBRATION_RHYTHMIC="rhythmic"; const val VIBRATION_OFF="off"
 val soundOptions=listOf(SOUND_NOTIFICATION to "صدای اعلان پیش‌فرض",SOUND_RINGTONE to "زنگ پیش‌فرض گوشی",SOUND_ALARM to "صدای هشدار گوشی",SOUND_SILENT to "بی‌صدا",SOUND_CUSTOM to "فایل صوتی دلخواه")
 val vibrationOptions=listOf(VIBRATION_DEFAULT to "لرزش معمولی",VIBRATION_SHORT to "لرزش کوتاه",VIBRATION_RHYTHMIC to "لرزش ریتمیک",VIBRATION_OFF to "بدون لرزش")
 fun normalizeSound(value:String?):String=soundOptions.firstOrNull{it.first==value}?.first?:SOUND_NOTIFICATION
 fun normalizeVibration(value:String?):String=vibrationOptions.firstOrNull{it.first==value}?.first?:VIBRATION_DEFAULT
 fun soundLabel(value:String)=soundOptions.first{it.first==normalizeSound(value)}.second
 fun vibrationLabel(value:String)=vibrationOptions.first{it.first==normalizeVibration(value)}.second
 fun channelId(sound:String,vibration:String,customUri:String?=null,customFileName:String?=null):String {
  val key = if (normalizeSound(sound) == SOUND_CUSTOM) {
   val uri = customFileName?.takeIf { it.isNotBlank() } ?: customUri?.takeIf { it.isNotBlank() }
   if (uri == null) "custom_missing" else {
    val digest = MessageDigest.getInstance("SHA-256")
     .digest(uri.toByteArray(Charsets.UTF_8))
    "custom_" + digest.take(12).joinToString("") { "%02x".format(it) }
   }
  } else normalizeSound(sound)
  return "hamrahyar_reminder_${key}_${normalizeVibration(vibration)}"
 }
 fun soundUri(preset:String):Uri?=when(normalizeSound(preset)){
  SOUND_RINGTONE->RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
  SOUND_ALARM->RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
  SOUND_SILENT,SOUND_CUSTOM->null
  else->RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
 }
 fun isCustomSoundAvailable(context:Context,uriString:String?):Boolean {
  if(uriString.isNullOrBlank()) return false
  return runCatching { context.contentResolver.openAssetFileDescriptor(Uri.parse(uriString),"r")?.use { true } ?: false }.getOrDefault(false)
 }
 fun resolvedSoundUri(context:Context,preset:String,customUri:String?,customFileName:String?=null):Uri? {
  if(normalizeSound(preset)==SOUND_CUSTOM) {
   if (!customFileName.isNullOrBlank()) {
   return runCatching {
    val file = ReminderAudioStore.resolve(context, customFileName)
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    runCatching {
     context.grantUriPermission("com.android.systemui", uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    uri
   }.getOrElse { RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION) }
  }
  if(isCustomSoundAvailable(context,customUri)) return Uri.parse(customUri)
  return RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
  }
  return soundUri(preset)
 }
 fun vibrationWaveform(preset:String):LongArray?=when(normalizeVibration(preset)){
  VIBRATION_OFF->null;VIBRATION_SHORT->longArrayOf(0L,140L);VIBRATION_RHYTHMIC->longArrayOf(0L,120L,100L,120L,220L,260L);else->longArrayOf(0L,220L)
 }
 fun preview(context:Context,preset:String,customUri:String?=null,customFileName:String?=null){val uri=resolvedSoundUri(context,preset,customUri,customFileName)?:return;runCatching{RingtoneManager.getRingtone(context,uri)?.play()}}
 fun previewVibration(context:Context,preset:String){
  val waveform=vibrationWaveform(preset)?:return
  runCatching {
   val vibrator=context.getSystemService(Context.VIBRATOR_SERVICE) as? android.os.Vibrator ?: return@runCatching
   if(!vibrator.hasVibrator()) return@runCatching
   vibrator.vibrate(android.os.VibrationEffect.createWaveform(waveform,-1))
  }
 }
}
