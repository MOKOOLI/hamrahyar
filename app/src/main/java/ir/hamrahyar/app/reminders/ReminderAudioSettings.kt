package ir.hamrahyar.app.reminders
import android.content.Context
import android.media.RingtoneManager
import android.net.Uri
/** Local presets; each sound/vibration pair maps to its own immutable Android notification channel. */
object ReminderAudioSettings {
 const val SOUND_NOTIFICATION="notification"; const val SOUND_RINGTONE="ringtone"; const val SOUND_ALARM="alarm"; const val SOUND_SILENT="silent"
 const val VIBRATION_DEFAULT="default"; const val VIBRATION_SHORT="short"; const val VIBRATION_RHYTHMIC="rhythmic"; const val VIBRATION_OFF="off"
 val soundOptions=listOf(SOUND_NOTIFICATION to "صدای اعلان پیش‌فرض",SOUND_RINGTONE to "زنگ پیش‌فرض گوشی",SOUND_ALARM to "صدای هشدار گوشی",SOUND_SILENT to "بی‌صدا")
 val vibrationOptions=listOf(VIBRATION_DEFAULT to "لرزش معمولی",VIBRATION_SHORT to "لرزش کوتاه",VIBRATION_RHYTHMIC to "لرزش ریتمیک",VIBRATION_OFF to "بدون لرزش")
 fun normalizeSound(value:String?):String=soundOptions.firstOrNull{it.first==value}?.first?:SOUND_NOTIFICATION
 fun normalizeVibration(value:String?):String=vibrationOptions.firstOrNull{it.first==value}?.first?:VIBRATION_DEFAULT
 fun soundLabel(value:String)=soundOptions.first{it.first==normalizeSound(value)}.second
 fun vibrationLabel(value:String)=vibrationOptions.first{it.first==normalizeVibration(value)}.second
 fun channelId(sound:String,vibration:String)="hamrahyar_reminder_${normalizeSound(sound)}_${normalizeVibration(vibration)}"
 fun soundUri(preset:String):Uri?=when(normalizeSound(preset)){SOUND_RINGTONE->RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);SOUND_ALARM->RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);SOUND_SILENT->null;else->RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)}
 fun vibrationWaveform(preset:String):LongArray?=when(normalizeVibration(preset)){VIBRATION_OFF->null;VIBRATION_SHORT->longArrayOf(0L,140L);VIBRATION_RHYTHMIC->longArrayOf(0L,120L,100L,120L,220L,260L);else->longArrayOf(0L,220L)}
 fun preview(context:Context,preset:String){val uri=soundUri(preset)?:return;runCatching{RingtoneManager.getRingtone(context,uri)?.play()}}
 fun previewVibration(context:Context,preset:String){
  val waveform=vibrationWaveform(preset)?:return
  runCatching {
   val vibrator=context.getSystemService(Context.VIBRATOR_SERVICE) as? android.os.Vibrator
    ?: return@runCatching
   if(!vibrator.hasVibrator()) return@runCatching
   vibrator.vibrate(android.os.VibrationEffect.createWaveform(waveform,-1))
  }
 }
}
