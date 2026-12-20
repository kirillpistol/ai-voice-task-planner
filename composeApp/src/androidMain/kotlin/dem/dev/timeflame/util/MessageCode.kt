package dem.dev.timeflame.util

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import dem.dev.timeflame.R
import dem.dev.timeflame.util.state.UiMessageCodes

@Composable
fun getMessage(messageCode: Int?): String {
    return when(messageCode) {
        UiMessageCodes.loggingIn -> stringResource(R.string.logging_in)
        UiMessageCodes.gotErrorLoggingInCheckYourCred -> stringResource(R.string.error_logging_in_check_your_cred)
        UiMessageCodes.creatingYourAccount -> stringResource(R.string.creating_your_account)
        UiMessageCodes.gotErrorWhileCreatingAccount -> stringResource(R.string.got_error_while_creating_account)
        UiMessageCodes.addAtLeast6Symbols -> stringResource(R.string.add_at_least_six_symbols)
        UiMessageCodes.passwordNeedsToContainBothSmallAndLarge -> stringResource(R.string.password_needs_to_contain_both_small_and_large)
        UiMessageCodes.addSpecialLetters -> stringResource(R.string.add_special_letters)
        UiMessageCodes.allGood -> stringResource(R.string.all_good)
        UiMessageCodes.startTypingYourPassword -> stringResource(R.string.start_typing_your_password)
        UiMessageCodes.sendingNewPassword -> stringResource(R.string.sending_new_password)
        UiMessageCodes.passwordWasSentToYourEmail -> stringResource(R.string.password_was_sent)
        UiMessageCodes.thereIsNoUserWithThisEmail -> stringResource(R.string.there_is_no_user)
        UiMessageCodes.fieldsCannotBeEmpty -> stringResource(R.string.fields_cannot_be_empty)
        UiMessageCodes.passwordStrengthLevel3Needed -> stringResource(R.string.password_strength_level_3_needed)
        UiMessageCodes.loadingTasks -> stringResource(R.string.loading_tasks)
        UiMessageCodes.gotErrorWhenGettingLocalUserId -> stringResource(R.string.error_loading_profile)
        UiMessageCodes.gotErrorLoadingTasks -> stringResource(R.string.error_loading_tasks)
        UiMessageCodes.updatingTask -> stringResource(R.string.updating_task)
        UiMessageCodes.errorGettingNextMonth -> stringResource(R.string.error_next_month)
        UiMessageCodes.errorGettingPreviousMonth -> stringResource(R.string.error_previous_month)
        UiMessageCodes.failedToGetCurrentMonth -> stringResource(R.string.error_current_month)
        UiMessageCodes.taskCreatedSuccessfully -> stringResource(R.string.task_created_successfully)
        UiMessageCodes.gotAnErrorWhileCreatingTask -> stringResource(R.string.error_saving_task)
        UiMessageCodes.voicePermissionDenied -> stringResource(R.string.voice_permission_denied)
        UiMessageCodes.voiceUnavailable -> stringResource(R.string.voice_unavailable)
        UiMessageCodes.voiceRecognitionFailed -> stringResource(R.string.voice_recognition_failed)
        UiMessageCodes.gotErrorDeletingTask -> stringResource(R.string.error_deleting_task)
        UiMessageCodes.taskSavedForSync -> stringResource(R.string.task_saved_for_sync)
        UiMessageCodes.voiceOfflineTypeTask -> stringResource(R.string.voice_offline_type_task)
        UiMessageCodes.voiceOfflineUnavailable -> stringResource(R.string.voice_offline_unavailable)
        UiMessageCodes.voiceNetworkFailed -> stringResource(R.string.voice_network_failed)
        UiMessageCodes.voiceNoSpeech -> stringResource(R.string.voice_no_speech)
        UiMessageCodes.voiceBusy -> stringResource(R.string.voice_busy)
        UiMessageCodes.voiceLanguageUnavailable -> stringResource(R.string.voice_language_unavailable)
        UiMessageCodes.voiceAudioFailed -> stringResource(R.string.voice_audio_failed)
        UiMessageCodes.voiceTimedOut -> stringResource(R.string.voice_timed_out)
        UiMessageCodes.authNetworkUnavailable -> stringResource(R.string.auth_network_unavailable)
        UiMessageCodes.trySignInOrResetPassword -> stringResource(R.string.auth_try_sign_in_or_reset)
        UiMessageCodes.passwordResetRequestFailed -> stringResource(R.string.auth_reset_failed)
        else -> stringResource(R.string.unexpected_error)
    }
}