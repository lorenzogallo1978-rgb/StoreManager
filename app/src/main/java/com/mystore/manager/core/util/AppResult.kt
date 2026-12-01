package com.mystore.manager.core.util

/**
 * غلاف موحّد لنتائج العمليات (نجاح أو فشل) حتى لا ينهار التطبيق
 * وتصل رسالة خطأ عربية واضحة إلى الشاشة.
 */
sealed class AppResult<out T> {
    data class Success<out T>(val data: T) : AppResult<T>()
    data class Error(val message: String, val cause: Throwable? = null) : AppResult<Nothing>()

    val isSuccess: Boolean get() = this is Success
    val isError: Boolean get() = this is Error

    fun getOrNull(): T? = when (this) {
        is Success -> data
        is Error -> null
    }

    fun errorMessageOrNull(): String? = when (this) {
        is Success -> null
        is Error -> message
    }
}
