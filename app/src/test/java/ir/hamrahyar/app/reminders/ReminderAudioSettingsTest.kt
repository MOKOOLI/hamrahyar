package ir.hamrahyar.app.reminders
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
class ReminderAudioSettingsTest {
 @Test fun unknownSoundFallsBackToNotification(){assertEquals(ReminderAudioSettings.SOUND_NOTIFICATION,ReminderAudioSettings.normalizeSound("bad"))}
 @Test fun unknownVibrationFallsBackToDefault(){assertEquals(ReminderAudioSettings.VIBRATION_DEFAULT,ReminderAudioSettings.normalizeVibration(null))}
 @Test fun soundAndVibrationPairsUseDistinctStableChannels(){val d=ReminderAudioSettings.channelId("notification","default");assertNotEquals(d,ReminderAudioSettings.channelId("silent","default"));assertNotEquals(d,ReminderAudioSettings.channelId("notification","rhythmic"));assertEquals(d,ReminderAudioSettings.channelId("notification","default"))}
 @Test fun customSoundChannelsAreDistinctByUri(){assertNotEquals(ReminderAudioSettings.channelId("custom","default","content://media/1"),ReminderAudioSettings.channelId("custom","default","content://media/2"))}
 @Test fun vibrationOffHasNoWaveform(){assertEquals(null,ReminderAudioSettings.vibrationWaveform(ReminderAudioSettings.VIBRATION_OFF))}
}
