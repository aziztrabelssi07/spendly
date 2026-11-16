package com.spendly.app.ui

import android.content.Context
import androidx.annotation.StringRes

data class UiText(@StringRes val resId: Int, val args: List<Any> = emptyList()) {
    fun asString(context: Context): String = context.getString(resId, *args.toTypedArray())
}