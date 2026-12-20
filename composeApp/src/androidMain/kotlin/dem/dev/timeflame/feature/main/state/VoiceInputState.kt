package dem.dev.timeflame.feature.main.state

enum class RecordingState {
    Idle, Recording, Processing, RecordingFinished
}

data class VoiceInputState(
    val recordingState: RecordingState = RecordingState.Idle,
    val currentRecognizedText: String = "",
    val manual: Boolean = false,
    val fallbackMessage: Int? = null
)