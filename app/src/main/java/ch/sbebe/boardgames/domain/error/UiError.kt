package ch.sbebe.boardgames.domain.error

import java.io.IOException

/**
 * Unified error types for UI layer.
 * Provides consistent error handling across all ViewModels.
 */
sealed class UiError {
    abstract val message: String

    /**
     * Network-related errors (no connectivity, timeout, server errors)
     */
    data class Network(
        override val message: String,
        val retry: (() -> Unit)? = null
    ) : UiError()

    /**
     * Validation errors for form fields
     */
    data class Validation(
        val field: String,
        override val message: String
    ) : UiError()

    /**
     * Generic errors that don't fit other categories
     */
    data class Generic(override val message: String) : UiError()

    /**
     * API-specific errors (rate limiting, auth, etc.)
     */
    data class Api(
        override val message: String,
        val code: Int? = null
    ) : UiError()

    companion object {
        /**
         * Convert a Throwable to an appropriate UiError type
         */
        fun from(error: Throwable, retry: (() -> Unit)? = null): UiError {
            return when (error) {
                is IOException -> Network(
                    message = "Network error. Please check your connection.",
                    retry = retry
                )
                is ValidationException -> Validation(
                    field = error.field,
                    message = error.message ?: "Validation failed"
                )
                is ApiException -> Api(
                    message = error.message ?: "API error",
                    code = error.code
                )
                else -> Generic(
                    message = error.message ?: "An unexpected error occurred"
                )
            }
        }
    }
}

/**
 * Exception for validation errors with field information
 */
class ValidationException(
    val field: String,
    override val message: String
) : Exception(message)

/**
 * Exception for API-specific errors
 */
class ApiException(
    override val message: String,
    val code: Int? = null
) : Exception(message)

/**
 * Extension function for easy conversion of Throwable to UiError
 */
fun Throwable.toUiError(retry: (() -> Unit)? = null): UiError = UiError.from(this, retry)

/**
 * Extension function to get a user-friendly error message
 */
fun Throwable.toUserMessage(): String = when (this) {
    is IOException -> "Network error. Please check your connection."
    is ValidationException -> message
    is ApiException -> message
    else -> message ?: "An unexpected error occurred"
}
