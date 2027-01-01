package ch.cluf.glossarium.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import ch.cluf.glossarium.R
import ch.cluf.glossarium.data.api.ApiFailure

/** French user message for an API failure (readable server message when present). */
@Composable
fun ApiFailure.message(): String = when (this) {
    ApiFailure.Offline -> stringResource(R.string.error_offline)
    ApiFailure.Unauthorized -> stringResource(R.string.error_unauthorized)
    is ApiFailure.Forbidden ->
        this.message?.takeIf { it.isNotBlank() } ?: stringResource(R.string.error_forbidden)
    is ApiFailure.NotFound ->
        this.message?.takeIf { it.isNotBlank() } ?: stringResource(R.string.error_not_found)
    is ApiFailure.BadRequest ->
        this.message?.takeIf { it.isNotBlank() } ?: stringResource(R.string.error_bad_request)
    ApiFailure.Server -> stringResource(R.string.error_server)
    ApiFailure.NotJson -> stringResource(R.string.error_not_json)
    ApiFailure.Malformed -> stringResource(R.string.error_malformed)
    is ApiFailure.Unexpected ->
        this.message?.takeIf { it.isNotBlank() } ?: stringResource(R.string.error_unexpected)
}
