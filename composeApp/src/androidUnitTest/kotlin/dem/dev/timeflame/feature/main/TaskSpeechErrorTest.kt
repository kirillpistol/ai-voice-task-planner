package dem.dev.timeflame.feature.main

import android.speech.SpeechRecognizer
import dem.dev.timeflame.util.state.UiMessageCodes
import kotlin.test.Test
import kotlin.test.assertEquals

class TaskSpeechErrorTest {
    @Test
    fun serviceFailureInLocalModeDoesNotAskForInternet() {
        for (error in listOf(
            SpeechRecognizer.ERROR_NETWORK,
            SpeechRecognizer.ERROR_SERVER_DISCONNECTED,
            SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE
        )) {
            assertEquals(UiMessageCodes.voiceOfflineUnavailable, voiceErrorMessage(error, onDeviceOnly = true))
        }
        assertEquals(UiMessageCodes.voiceNetworkFailed, voiceErrorMessage(SpeechRecognizer.ERROR_NETWORK))
    }

    @Test
    fun localPermissionAndNoMatchErrorsRemainSpecific() {
        assertEquals(UiMessageCodes.voicePermissionDenied, voiceErrorMessage(SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS, true))
        assertEquals(UiMessageCodes.voiceNoSpeech, voiceErrorMessage(SpeechRecognizer.ERROR_NO_MATCH, true))
    }
}
