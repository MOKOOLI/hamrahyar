package ir.hamrahyar.app.reminders
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
class ReminderAudioSettingsTest {
 @Test fun unknownSoundFallsBackToNotification(){assertEquals(ReminderAudioSettings.SOUND_NOTIFICATION,ReminderAudioSettings.normalizeSound("bad"))}
 @Test fun unknownVibrationFallsBackToDefault(){assertEquals(ReminderAudioSettings.VIBRATION_DEFAULT,ReminderAudioSettings.normalizeVibration(null))}
 @Test fun soundAndVibrationPairsUseDistinctStableChannels(){val d=ReminderAudioSettings.channelId("notification","default");assertNotEquals(d,ReminderAudioSettings.channelId("silent","default"));assertNotEquals(d,ReminderAudioSettings.channelId("notification","rhythmic"));assertEquals(d,ReminderAudioSettings.channelId("notification","default"))}
 @Test fun customSoundChannelsAreDistinctByUri(){assertNotEquals(ReminderAudioSettings.channelId("custom","default","content://media/1"),ReminderAudioSettings.channelId("custom","default","content://media/2"))}
 @Test fun customSoundChannelsAvoidKnownJavaHashCollisions(){assertNotEquals(ReminderAudioSettings.channelId("custom","default","Aa"),ReminderAudioSettings.channelId("custom","default","BB"))}
 @Test fun customSoundChannelIdsDoNotExposeProviderUris(){val id=ReminderAudioSettings.channelId("custom","default","content://private/provider/secret");org.junit.Assert.assertFalse(id.contains("content://"));org.junit.Assert.assertTrue(id.startsWith("hamrahyar_reminder_custom_"))}
 @Test fun privateAudioChannelsAreStableAndSeparatedByStoredFile(){val first=ReminderAudioSettings.channelId("custom","default",null,"11111111-1111-1111-1111-111111111111.mp3");val same=ReminderAudioSettings.channelId("custom","default",null,"11111111-1111-1111-1111-111111111111.mp3");val second=ReminderAudioSettings.channelId("custom","default",null,"22222222-2222-2222-2222-222222222222.mp3");assertEquals(first,same);assertNotEquals(first,second)}
 @Test fun privateAudioChannelDoesNotExposeStoredFileName(){val name="11111111-1111-1111-1111-111111111111.mp3";val id=ReminderAudioSettings.channelId("custom","default",null,name);org.junit.Assert.assertFalse(id.contains(name));org.junit.Assert.assertTrue(id.startsWith("hamrahyar_reminder_custom_"))}
 @Test fun vibrationOffHasNoWaveform(){assertEquals(null,ReminderAudioSettings.vibrationWaveform(ReminderAudioSettings.VIBRATION_OFF))}
}
